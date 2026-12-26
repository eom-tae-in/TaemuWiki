package ch61;

import static kit.Kit.*;
import static ride.Ride.*;

import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.sun.net.httpserver.HttpServer;
import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.net.InetSocketAddress;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import kit.*;
import org.springframework.context.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.filter.OncePerRequestFilter;
import ride.*;

/** 공개키 주소와 회수 장부(진짜 Redis)를 멈춰 놓고 업무마다 무엇을 답하는지 봐요. */
public class Outage {
    static final RSAKey key = Keys.newKey(); static HttpServer keys; static int port; static RedisCommands<String, String> redis, admin; static final AtomicInteger ASKED = new AtomicInteger();
    static void keysUp() throws Exception { keys = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0); port = keys.getAddress().getPort(); keys.createContext("/jwks", x -> { byte[] b = new JWKSet(key.toPublicJWK()).toString().getBytes(); x.getResponseHeaders().add("Content-Type", "application/json"); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close(); }); keys.start(); }

    // #region ask
    enum Answer { OK, CUT, UNKNOWN }

    /** 회수 장부에 물어봐요. 답이 없으면 "모름"이에요. 허락도 거절도 아니에요. */
    static Answer ask(String who) {
        if (!BREAKER.mayCall()) return Answer.UNKNOWN;
        try {
            ASKED.incrementAndGet();
            boolean cut = redis.exists("cut:" + who) > 0;
            BREAKER.good();
            return cut ? Answer.CUT : Answer.OK;
        } catch (RedisException e) {
            BREAKER.bad();
            return Answer.UNKNOWN;
        }
    }
    // #endregion
    // #region breaker
    /** 세 번 이어서 실패하면 2초 동안 안 물어봐요. 그 뒤 하나만 보내 봐요. */
    static class Breaker {
        int failed; long openUntil; boolean on = true;
        synchronized boolean mayCall() {
            if (!on || failed < 3) return true;
            if (System.nanoTime() < openUntil) return false;
            openUntil = System.nanoTime() + 2_000_000_000L;   // 나 하나만 시험
            return true;
        }
        synchronized void good() { failed = 0; }
        synchronized void bad() {
            if (++failed >= 3) openUntil = System.nanoTime() + 2_000_000_000L;
        }
    }
    // #endregion
    static final Breaker BREAKER = new Breaker();

    static JwtDecoder made;
    // #region decoder
    static JwtDecoder decoder() {
        var http = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        http.setConnectTimeout(Duration.ofMillis(300));     // 처음 값은 30초
        http.setReadTimeout(Duration.ofMillis(300));
        var decoder = NimbusJwtDecoder.withJwkSetUri(KEYS_URL)
                .restOperations(new org.springframework.web.client.RestTemplate(http))
                .validateType(false).build();
        // #endregion
        decoder.setJwtValidator(JwtValidators.createAtJwtValidator().issuer(ISSUER).audience(API).clientId(CLIENT).build()); return decoder;
    }
    static String KEYS_URL;

    @Boot @Import({ErrorDoor.class, Doors.class}) static class App {
        @Bean @org.springframework.core.annotation.Order(1) SecurityFilterChain open(HttpSecurity http) throws Exception { return http.securityMatcher("/health").authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }
        @Bean SecurityFilterChain api(HttpSecurity http) throws Exception {
            boolean kind = Boolean.getBoolean("ch61.kind"); if (kind) http.addFilterBefore(new CannotTell(), BearerTokenAuthenticationFilter.class);
            return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(j -> j.decoder(t -> made.decode(t)))).build();
        }
    }
    // #region cannot
    /** 확인할 수 없는 것은 "네 토큰이 틀렸다"가 아니에요. 401 대신 503. */
    static class CannotTell extends OncePerRequestFilter {
        protected void doFilterInternal(HttpServletRequest q,
                HttpServletResponse r, FilterChain next)
                throws java.io.IOException, ServletException {
            try {
                next.doFilter(q, r);
            } catch (AuthenticationServiceException e) {
                r.setHeader("Retry-After", "5");
                r.setStatus(503);
            }
        }
    }
    // #endregion

    static final Queue<String[]> PENDING = new ConcurrentLinkedQueue<>(); static final AtomicInteger NO = new AtomicInteger();
    @RestController static class Doors {
        @GetMapping("/health") String health() { return "ok"; }
        // #region work
        @GetMapping("/work/rides")                      // 내 대여 보기
        ResponseEntity<String> read(@AuthenticationPrincipal Jwt who) {
            return switch (ask(who.getSubject())) {
                case CUT -> ResponseEntity.status(401).build();
                case OK -> ResponseEntity.ok("R1");
                case UNKNOWN -> fresh(who) ? ResponseEntity.ok("R1") : later();
            };
        }
        @PostMapping("/work/rides")                     // 새로 빌리기
        ResponseEntity<String> rent(@AuthenticationPrincipal Jwt who) {
            return switch (ask(who.getSubject())) {
                case CUT -> ResponseEntity.status(401).build();
                case OK -> ResponseEntity.ok("빌림");
                case UNKNOWN -> later();
            };
        }
        @PostMapping("/work/return")                    // 반납
        ResponseEntity<String> giveBack(@AuthenticationPrincipal Jwt who) {
            return switch (ask(who.getSubject())) {
                case CUT -> ResponseEntity.status(401).build();
                case OK -> ResponseEntity.ok("반납함");
                case UNKNOWN -> {                       // 시각만 먼저 받아 둠
                    PENDING.add(new String[]{who.getSubject(),
                            Instant.now().toString()});
                    yield ResponseEntity.accepted().body("확인 중");
                }
            };
        }
        /** 5분 안에 받은 토큰이면, 회수를 놓쳐도 5분까지예요. */
        static boolean fresh(Jwt who) {
            return who.getIssuedAt().isAfter(Instant.now().minusSeconds(300));
        }
        static ResponseEntity<String> later() {
            return ResponseEntity.status(503).header("Retry-After", "5").build();
        }
        // #endregion
        @PostMapping("/work/admin") ResponseEntity<String> grant(@AuthenticationPrincipal Jwt who) { return rent(who); }
        // 반례 둘: 모르면 통과, 모르면 모두 멈춤
        @RequestMapping("/{way:skip|stop}/{what}") ResponseEntity<String> naive(@PathVariable String way, @AuthenticationPrincipal Jwt who) { return switch (ask(who.getSubject())) { case CUT -> ResponseEntity.status(401).build(); case OK -> ResponseEntity.ok("함"); case UNKNOWN -> way.equals("skip") ? ResponseEntity.ok("함") : later(); }; }
    }
    // #region settle
    /** 장부가 돌아온 뒤, 받아 둔 반납을 하나씩 확인해요. */
    static Map<String, List<String>> settle() {
        var out = new TreeMap<String, List<String>>();
        for (String[] p; (p = PENDING.poll()) != null; )
            out.computeIfAbsent(switch (ask(p[0])) {
                case OK -> "확정";
                case CUT -> "사람이 확인";           // 자전거는 돌아왔을 수 있음
                case UNKNOWN -> "아직";
            }, k -> new ArrayList<>()).add(p[0]);
        return out;
    }
    // #endregion

    static String token(String who, int ageSeconds) { var now = Instant.now(); return PEN.encode(JwtEncoderParameters.from(JwsHeader.with(org.springframework.security.oauth2.jose.jws.SignatureAlgorithm.RS256).type("at+jwt").build(), JwtClaimsSet.builder().issuer(ISSUER).subject(who).audience(List.of(API)).id(UUID.randomUUID().toString()).issuedAt(now.minusSeconds(ageSeconds)).expiresAt(now.plusSeconds(600)).claim("client_id", CLIENT).claim("scope", READ).build())).getTokenValue(); }
    static final JwtEncoder PEN = new Keys().encoder(new ImmutableJWKSet<>(new JWKSet(key)));
    static void heal() { BREAKER.failed = 0; }
    /** Redis를 진짜로 멈춰요(CLIENT PAUSE). 일찍 깨울 수 없어서 끝날 때까지 기다려요. */
    static long until; static void pause(int ms) { admin.clientPause(ms); until = System.nanoTime() + ms * 1_000_000L; }
    static void over() { nap((int) Math.max(0, (until - System.nanoTime()) / 1_000_000) + 200); }

    public static void main(String[] args) throws Exception {
        String url = System.getenv("REDIS_URL"); if (url == null) { System.err.println("Redis가 없어요. 먼저 ./box up redis"); System.exit(2); }
        var client = RedisClient.create(url); var line = client.connect(); redis = line.sync(); admin = client.connect().sync(); admin.set("cut:u9", "1"); keysUp(); KEYS_URL = "http://127.0.0.1:" + port + "/jwks";

        int[] w = {42, 14, 14}; row(w, "공개키 주소가 멈췄을 때", "그대로 둠", "503으로 바꿈"); String t1 = token("u1", 10); var got = new Object[2][3];
        for (int k = 0; k < 2; k++) { System.setProperty("ch61.kind", "" + (k == 1)); keys.stop(0); made = decoder(); try (var s = Web.start(App.class)) { var c = s.caller().with(t1); got[k][0] = c.get("/work/rides").status(); keysUp(); c.get("/work/rides"); keys.stop(0); got[k][1] = c.get("/work/rides").status(); var r = s.caller().with(token("u1", 10).replaceFirst("\\.[^.]*$", ".AAAA")).get("/work/rides"); got[k][2] = r.status(); keysUp(); } }
        String[] when = {"방금 켜져 키를 못 받은 서버", "키를 받아 둔 서버", "키를 받아 둔 서버에 위조한 토큰"}; for (int i = 0; i < 3; i++) row(w, when[i], got[0][i], got[1][i]);

        System.setProperty("ch61.kind", "true"); made = decoder();
        try (var s = Web.start(App.class)) {
            var u1 = s.caller().with(token("u1", 10)); var old = s.caller().with(token("u1", 400)); var u9 = s.caller().with(token("u9", 10)); u1.get("/work/rides");
            String[][] jobs = {{"내 대여 보기", "GET", "rides"}, {"새로 빌리기", "POST", "rides"}, {"반납", "POST", "return"}, {"관리자 권한 주기", "POST", "admin"}};
            say(""); int[] v = {28, 13, 14, 14, 11}; row(v, "답: 정상 u1 / 회수된 u9", "평소", "모르면 통과", "모르면 멈춤", "업무마다"); var normal = new String[4]; for (int i = 0; i < 4; i++) normal[i] = pair(u1, u9, "work", jobs[i]);
            line.setTimeout(Duration.ofMillis(100)); pause(5_000); for (int i = 0; i < 4; i++) row(v, jobs[i][0], normal[i], pair(u1, u9, "skip", jobs[i]), pair(u1, u9, "stop", jobs[i]), pair(u1, u9, "work", jobs[i]));
            say("7분 전에 받은 토큰으로 내 대여 보기: %d", old.get("/work/rides").status()); over(); heal(); say("장부가 돌아온 뒤 받아 둔 반납: %s", settle());
        }

        say(""); int[] x = {34, 18, 18, 14}; row(x, "Redis가 멈춘 동안 24개 요청", "모두 끝날 때까지", "상관없는 /health", "Redis를 부름");
        for (boolean quick : new boolean[]{false, true}) try (var s = Web.start(App.class, "server.tomcat.threads.max=8", "server.tomcat.threads.min-spare=8")) {
            heal(); BREAKER.on = quick; line.setTimeout(quick ? Duration.ofMillis(100) : Duration.ofSeconds(2)); var c = s.caller().with(token("u1", 10)); c.get("/work/rides"); s.caller().get("/health"); ASKED.set(0); pause(quick ? 2_000 : 8_000); long t0 = System.nanoTime();
            try (var pool = Executors.newVirtualThreadPerTaskExecutor()) { var all = new ArrayList<Future<?>>(); for (int i = 0; i < 24; i++) all.add(pool.submit(() -> c.get("/work/rides"))); nap(60); long h = System.nanoTime(); s.caller().get("/health"); double health = (System.nanoTime() - h) / 1e9; for (var f : all) f.get(); row(x, quick ? "0.1초 기다리고 차단기" : "2초 기다림", "%.1f초".formatted((System.nanoTime() - t0) / 1e9), "%.1f초".formatted(health), ASKED.get() + "번"); }
            over();
        }
        client.shutdown(); keys.stop(0); System.exit(0);
    }
    static String pair(Web.Caller a, Web.Caller b, String way, String[] job) { heal(); return a.send(job[1], "/" + way + "/" + job[2], null).status() + " / " + b.send(job[1], "/" + way + "/" + job[2], null).status(); }
}
