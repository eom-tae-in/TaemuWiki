package ch46;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import jakarta.servlet.http.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import ride.*;

/** 로그아웃 방법마다 무엇이 끝나고 무엇이 남는지 봐요. 인가 서버와 웹 앱은 따로 켜져요. */
public class WhatEnds {
    static final String SECRET = random(); static final int LIFE = 3; static String issuer;

    @Boot @Import({Issuer.class, PortalDoor.class, Keys.class, ErrorDoor.class}) static class Auth {
        @Bean @Primary RegisteredClientRepository apps() {
            return new InMemoryRegisteredClientRepository(RegisteredClient.withId("web").clientId("ride-web").clientSecret("{noop}" + SECRET).clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC).authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE).authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                    .redirectUri(CALLBACK).postLogoutRedirectUri(WEB + "/bye").scope("openid").scope(READ).clientSettings(ClientSettings.builder().requireProofKey(true).build())
                    .tokenSettings(TokenSettings.builder().reuseRefreshTokens(false).accessTokenTimeToLive(Duration.ofSeconds(LIFE)).refreshTokenTimeToLive(Duration.ofDays(14)).build()).build());
        }
    }

    /** 한 기기의 로그인이 갖고 있는 것. */
    record Device(String who, String name, String refresh, HttpSession session, List<SseEmitter> streams) { }

    // #region devices
    /** 기기마다 딸린 것을 한 줄로 모아 둬요. 그래야 한꺼번에 끝낼 수 있어요. */
    @Component static class Devices {
        final Map<String, Device> all = new ConcurrentHashMap<>();

        /** 이 기기에 딸린 것을 모두 끝내요. */
        void end(String id) {
            Device d = all.remove(id);
            if (d == null) return;
            try { d.session().invalidate(); }               // 웹 앱의 세션
            catch (IllegalStateException already) { }       // 벌써 끝났어요
            revoke(d.refresh());                            // 인가 서버의 갱신 토큰
            d.streams().forEach(SseEmitter::complete);      // 열린 구독
        }
        /** 이 사람의 모든 기기를 끝내요. */
        void endAll(String who) {
            all.entrySet().stream().filter(e -> e.getValue().who().equals(who))
                    .map(Map.Entry::getKey).toList().forEach(this::end);
        }
    }
    // #endregion
    static void revoke(String refresh) { new Web.Caller(issuer).post("/oauth2/revoke", Map.of("token", refresh), "Authorization", basic("ride-web", SECRET)); }

    @Boot @Import({Devices.class, Pages.class, ErrorDoor.class}) static class App {
        @Bean @Order(1) SecurityFilterChain api(HttpSecurity http) throws Exception {
            var d = NimbusJwtDecoder.withJwkSetUri(issuer + "/oauth2/jwks").validateType(false).build(); d.setJwtValidator(new JwtTimestampValidator(Duration.ZERO));
            return http.securityMatcher("/api/**").sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(j -> j.decoder(d))).build();
        }
        @Bean @Order(2) SecurityFilterChain app(HttpSecurity http) throws Exception { return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }   // 시험이라 주소만 열어요
    }
    @RestController static class Pages {
        final Devices devices; Pages(Devices d) { devices = d; ticker.scheduleAtFixedRate(() -> devices.all.values().forEach(x -> x.streams().forEach(e -> { try { e.send("tick"); } catch (Exception gone) { } })), 100, 100, TimeUnit.MILLISECONDS); }
        static final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(r -> { var t = new Thread(r); t.setDaemon(true); return t; });
        @PostMapping("/enter") String enter(HttpServletRequest q, @RequestParam String who, @RequestParam String device, @RequestParam String refresh) { var s = q.getSession(true); String id = s.getId(); s.setAttribute("who", who); devices.all.put(id, new Device(who, device, refresh, s, new CopyOnWriteArrayList<>())); return id; }
        @GetMapping("/me") org.springframework.http.ResponseEntity<String> me(HttpServletRequest q) { var s = q.getSession(false); return s == null || s.getAttribute("who") == null ? org.springframework.http.ResponseEntity.status(401).build() : org.springframework.http.ResponseEntity.ok((String) s.getAttribute("who")); }
        @PostMapping("/logout-session") void only(HttpServletRequest q) { var s = q.getSession(false); if (s != null) s.invalidate(); }
        @PostMapping("/logout-device") void device(HttpServletRequest q) { var s = q.getSession(false); if (s != null) devices.end(s.getId()); }
        @PostMapping("/logout-all") void all(HttpServletRequest q) { var s = q.getSession(false); if (s != null) devices.endAll((String) s.getAttribute("who")); }
        @GetMapping("/api/rental") String rental() { return "B17"; }
        @GetMapping("/api/events/{id}") SseEmitter events(@PathVariable String id) { var e = new SseEmitter(0L); devices.all.get(id).streams().add(e); return e; }
    }

    /** 이용자의 기기 하나. 쿠키 통 둘과 토큰, 열어 둔 구독을 들고 있어요. */
    static final class Phone {
        final Web.Caller atAuth = auth.caller(), atApp = app.caller(); final String access, refresh, id, session; volatile long heard = System.nanoTime(); final Thread reader;
        Phone(String name) throws Exception {
            PortalDoor.login(atAuth, "u1"); var t = new Trip("ride-web", CALLBACK, "openid " + READ); var f = t.swap(t.go(atAuth).query("code")); f.remove("client_id");
            String body = auth.caller().post("/oauth2/token", f, "Authorization", basic("ride-web", SECRET)).body(); access = field(body, "access_token"); refresh = field(body, "refresh_token"); id = field(body, "id_token");
            session = atApp.post("/enter", Map.of("who", "u1", "device", name, "refresh", refresh)).body();
            var con = (HttpURLConnection) URI.create(app.url("/api/events/" + session)).toURL().openConnection(Proxy.NO_PROXY); con.setRequestProperty("Authorization", "Bearer " + access); con.setRequestProperty("Accept", "text/event-stream");
            var in = new BufferedReader(new InputStreamReader(con.getInputStream())); reader = Thread.ofPlatform().daemon().start(() -> { try { while (in.readLine() != null) heard = System.nanoTime(); } catch (IOException e) { } });
        }
        boolean copied(Map<String, String> jar) { var b = app.caller(); b.cookies.putAll(jar); return b.get("/me").status() == 200; }
        boolean silent() { var t = new Trip("ride-web", CALLBACK, "openid " + READ); return t.go(atAuth).query("code") != null; }
        boolean api() { return app.caller().with(access).get("/api/rental").status() == 200; }
        boolean stream() { nap(300); return System.nanoTime() - heard < 250_000_000L; }
        boolean renew() { return auth.caller().post("/oauth2/token", Map.of("grant_type", "refresh_token", "refresh_token", refresh), "Authorization", basic("ride-web", SECRET)).status() == 200; }
    }
    static Web.Server auth, app;
    static String w(boolean alive) { return alive ? "남음" : "끝남"; }

    public static void main(String[] args) throws Exception {
        auth = Web.start(Auth.class, "spring.main.allow-bean-definition-overriding=true"); issuer = auth.url(""); app = Web.start(App.class);
        try {
            String[] ways = {"브라우저의 쿠키만 지움", "웹 앱의 세션만 끝냄", "이 기기에 딸린 것을 끝냄", "+ 인가 서버에서도 로그아웃", "모든 기기 끝내기"};
            String[] parts = {"웹 앱 세션(복사한 쿠키)", "인가 서버의 로그인", "갱신 토큰", "액세스 토큰", "열린 구독", "다른 기기의 세션", "다른 기기의 갱신 토큰"}; var cells = new String[parts.length][ways.length];
            for (int i = 0; i < ways.length; i++) {
                var phone = new Phone("phone"); var tablet = new Phone("tablet"); var copy = Map.copyOf(phone.atApp.cookies);
                switch (i) {
                    case 0 -> phone.atApp.cookies.clear();
                    case 1 -> phone.atApp.post("/logout-session");
                    case 2 -> phone.atApp.post("/logout-device");
                    case 3 -> { phone.atApp.post("/logout-device"); phone.atAuth.get("/connect/logout?" + Web.form(Map.of("id_token_hint", phone.id, "post_logout_redirect_uri", WEB + "/bye"))); }
                    default -> phone.atApp.post("/logout-all");
                }
                boolean api = phone.api(); boolean[] now = {phone.copied(copy), phone.silent(), phone.renew(), api, phone.stream(), tablet.copied(tablet.atApp.cookies), tablet.renew()}; for (int p = 0; p < parts.length; p++) cells[p][i] = w(now[p]);
                if (i == 0) { nap(LIFE * 1000); late = new String[]{w(phone.api()), w(phone.stream())}; }
                app.get(Devices.class).endAll("u1");
            }
            if (args.length > 0 && args[0].equals("H01")) {
                String[] where = {"웹 앱 서버", "인가 서버", "인가 서버의 장부", "나간 곳마다", "대여 API", "웹 앱 서버", "인가 서버의 장부"}; int[] h = {28, 20, 16, 12}; row(h, "상태", "사는 곳", "이 기기 끝내기", "모든 기기 끝내기"); for (int p = 0; p < parts.length; p++) row(h, parts[p], where[p], cells[p][2], cells[p][4]); return;
            }
            for (int i = 0; i < ways.length; i++) say("%s %s", new String[]{"가", "나", "다", "라", "마"}[i], ways[i]);
            int[] v = {28, 8, 8, 8, 8, 8}; say(""); row(v, "누른 직후", "가", "나", "다", "라", "마"); for (int p = 0; p < parts.length; p++) row(v, parts[p], cells[p][0], cells[p][1], cells[p][2], cells[p][3], cells[p][4]);
            int[] z = {28, 8}; say(""); row(z, "액세스 토큰의 기한이 지난 뒤", ""); row(z, "액세스 토큰", late[0]); row(z, "그 토큰으로 연 구독", late[1]);
        } finally { app.close(); auth.close(); }
    }
    static String[] late;
}
