package ch52;

import static kit.Kit.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Path;
import java.security.Principal;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import java.util.Map;
import javax.net.ssl.*;
import kit.*;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ride.*;

/** 진짜 nginx를 게이트웨이로 두고, 안쪽 대여 서비스가 "u1이에요"라는 말을 다섯 방법으로 믿어 봐요. */
public class Gateway {
    static final String INNER = "https://gateway.internal.test";      // 내부용 토큰을 내주는 곳
    static final String RENTAL = "rental-internal", NOTICE = "notice-internal";

    // #region rental
    /** 안쪽의 대여 서비스. 문이 어떤 방법이든 업무 코드는 같아요. */
    @RestController static class Rental {
        static final Map<String, String> OWNER = Map.of("R1", "u1", "R2", "u2");

        @GetMapping("/rentals/{id}")
        String mine(@PathVariable String id, HttpServletRequest q) {
            if (!who(q).equals(OWNER.get(id)))                        // 객체 권한
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            return id;
        }
        @GetMapping("/unchecked/{id}")
        String any(@PathVariable String id, HttpServletRequest q) {
            who(q);
            return id;               // "게이트웨이가 다 봤겠지"
        }
        /** 토큰 문이면 검증한 토큰의 주인, 머리글 문이면 적혀 온 이름. */
        static String who(HttpServletRequest q) {
            var user = q.getUserPrincipal() instanceof JwtAuthenticationToken t
                    ? t.getName() : q.getHeader("X-User-Id");
            if (user == null)
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
            return user;
        }
    }
    // #endregion

    /** 머리글을 그대로 믿는 문. */
    @Boot @Import({Rental.class, ErrorDoor.class}) static class Trusting {
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }
    }
    /** 상호 TLS로 들어온 쪽이 게이트웨이일 때만 머리글을 믿는 문. */
    @Boot @Import({Rental.class, ErrorDoor.class}) static class OnlyGateway {
        // #region x509
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
            return http
                    .x509(x -> x.userDetailsService(name ->     // 인증서의 CN
                            User.withUsername(name).password("")
                                    .authorities("CALLER_" + name).build()))
                    .authorizeHttpRequests(a -> a
                            .anyRequest().hasAuthority("CALLER_gateway"))
                    .build();
        }
        // #endregion
    }
    /** 사내 인증 기관의 인증서만 있으면 누구든 들이는 문. */
    @Boot @Import({Rental.class, ErrorDoor.class}) static class AnyCaller {
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
            return http.x509(x -> x.userDetailsService(name -> User.withUsername(name).password("").authorities("CALLER_" + name).build())).authorizeHttpRequests(a -> a.anyRequest().authenticated()).build();
        }
    }
    /** 서명한 토큰만 믿는 문. 누가 서명한, 누구에게 가는 토큰인지 설정으로 받아요. */
    @Boot @Import({Rental.class, ErrorDoor.class}) static class SignedOnly {
        // #region inner
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
            return http.authorizeHttpRequests(a -> a.anyRequest().authenticated())
                    .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
                    .build();
        }
        @Bean JwtDecoder decoder(Trusted from) {
            var decoder = NimbusJwtDecoder.withPublicKey(from.key())
                    .validateType(false).build();
            decoder.setJwtValidator(JwtValidators.createAtJwtValidator()
                    .issuer(from.issuer())          // 게이트웨이가 낸 것
                    .audience(from.audience())      // 나(대여 서비스)에게 온 것
                    .clientId(from.client()).build());
            return decoder;
        }
        // #endregion
        @Bean Trusted trusted(org.springframework.core.env.Environment env) { return "inner".equals(env.getProperty("lab.trust")) ? inner : outer; }
    }
    record Trusted(RSAPublicKey key, String issuer, String audience, String client) { }
    static Trusted inner, outer;

    /** 게이트웨이의 확인 창구. nginx가 요청마다 여기에 먼저 물어요. */
    @Boot @Import(ErrorDoor.class) static class Checker {
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
            return http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build();
        }
        @Bean JwtDecoder decoder() throws Exception {
            var d = NimbusJwtDecoder.withPublicKey(outer.key()).validateType(false).build();
            d.setJwtValidator(JwtValidators.createAtJwtValidator().issuer(outer.issuer()).audience(outer.audience()).clientId(outer.client()).build()); return d;
        }
        @RestController static class Desk {
            // #region desk
            /** 바깥 토큰을 확인하고, 안쪽에서 쓸 이름과 짧은 토큰을 돌려줘요. */
            @GetMapping("/check")
            void check(Principal who, HttpServletResponse out) {
                out.setHeader("X-User-Id", who.getName());
                out.setHeader("X-Inner-Token", Mint.token(gatewayKey, s -> {
                    s.issuer = INNER; s.sub = who.getName(); s.client = "gateway";
                    s.audience = List.of(RENTAL);             // 갈 곳 하나만
                    s.until = 60;                             // 1분
                }));
            }
            // #endregion
        }
    }
    static JwtEncoder gatewayKey;

    // #region conf
    static final String CONF = """
            server {
              listen PORT;
              location = /_check {             # 확인 창구. 밖에서는 못 불러요
                internal;
                proxy_pass http://CHECK/check;
                proxy_pass_request_body off;
                proxy_set_header Content-Length "";
              }
              auth_request     /_check;        # 아래 길은 모두 먼저 물어봐요
              auth_request_set $who   $upstream_http_x_user_id;
              auth_request_set $inner $upstream_http_x_inner_token;

              location /raw/ {                 # 1. 온 머리글을 그대로
                proxy_pass http://TRUST/;
              }
              location /set/ {                 # 2. 확인한 이름으로 덮어씀
                proxy_set_header X-User-Id $who;
                proxy_set_header Authorization "";
                proxy_pass http://TRUST/;
              }
              location /mtls/ {                # 3. 2 + 게이트웨이의 인증서
                proxy_set_header X-User-Id $who;
                proxy_set_header Authorization "";
                proxy_ssl_certificate     /lab/it.crt;
                proxy_ssl_certificate_key /lab/it.key;
                proxy_ssl_trusted_certificate /lab/ca.crt;
                proxy_ssl_verify on;           # 안쪽 서버도 확인해요
                proxy_ssl_name rental.internal.test;
                proxy_pass https://TLS/;
              }
              location /inner/ {               # 4. 게이트웨이가 서명한 토큰
                proxy_set_header X-User-Id "";
                proxy_set_header Authorization "Bearer $inner";
                proxy_pass http://INNER/;
              }
              location /pass/ {                # 5. 원래 토큰을 그대로
                proxy_set_header X-User-Id "";
                proxy_pass http://PASS/;
              }
            }""";
    // #endregion

    static String at(Web.Server s) { return "127.0.0.1:" + s.port(); }
    static String[] tls(Path mine) {
        return new String[]{"server.ssl.key-store=" + mine, "server.ssl.key-store-password=" + Tls.PASSWORD, "server.ssl.key-alias=it",
                "server.ssl.trust-store=" + mine, "server.ssl.trust-store-password=" + Tls.PASSWORD, "server.ssl.client-auth=need"};
    }
    /** 게이트웨이를 안 거치고 안쪽 서비스를 자기 인증서로 불러요. */
    static String straight(SSLContext how, Web.Server to) throws Exception {
        var http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).sslContext(how).build();
        var q = HttpRequest.newBuilder(URI.create("https://rental.internal.test:" + to.port() + "/rentals/R2")).header("X-User-Id", "u2").build();
        try { return "" + http.send(q, HttpResponse.BodyHandlers.ofString()).statusCode(); } catch (SSLException e) { return "연결 거절"; }
    }

    public static void main(String[] args) throws Exception {
        Tls.hosts("rental.internal.test");
        var out = Keys.newKey(); var in = Keys.newKey(); var keys = new Keys();
        JwtEncoder portal = keys.encoder(keys.jwks(out)); gatewayKey = keys.encoder(keys.jwks(in));
        outer = new Trusted(out.toRSAPublicKey(), Ride.ISSUER, Ride.API, Ride.CLIENT); inner = new Trusted(in.toRSAPublicKey(), INNER, RENTAL, "gateway");
        var ca = Tls.ca("사내 인증 기관"); Path gateway = ca.issue("gateway", 30), notice = ca.issue("notice", 30), rental = ca.issue("rental.internal.test", 30);
        try (var check = Web.start(Checker.class); var trust = Web.start(Trusting.class); var tls = Web.start(OnlyGateway.class, tls(rental));
             var loose = Web.start(AnyCaller.class, tls(rental)); var signed = Web.start(SignedOnly.class, "lab.trust=inner"); var pass = Web.start(SignedOnly.class, "lab.trust=outer");
             var nginx = new Nginx(CONF.replace("CHECK", at(check)).replace("TRUST", at(trust)).replace("INNER", at(signed)).replace("PASS", at(pass))
                     .replace("https://TLS", "https://" + at(tls)), Tls.pem(gateway))) {
            var g = nginx.caller(); String u1 = "Bearer " + Mint.access(portal, "u1", Ride.READ), u2 = "Bearer " + Mint.access(portal, "u2", Ride.READ);
            // 알림 서비스가 들고 있던 것: 게이트웨이가 알림 서비스 앞으로 끊어 준 u2의 토큰, 그대로 전달받은 u2의 토큰
            String toNotice = "Bearer " + Mint.token(gatewayKey, s -> { s.issuer = INNER; s.sub = "u2"; s.client = "gateway"; s.audience = List.of(NOTICE); s.until = 60; });

            say("토큰 없이 게이트웨이로: %d", g.get("/set/rentals/R1").status());
            say("확인 창구를 밖에서 바로: %d", g.get("/_check", "Authorization", u1).status()); say("");
            int[] w = {24, 9, 12, 12, 13, 8}; String[][] ways = {{"머리글을 그대로 넘김", "raw"}, {"확인한 이름으로 덮어씀", "set"}, {"덮어씀 + 상호 TLS", "mtls"}, {"내부용 서명 토큰", "inner"}, {"원래 토큰을 그대로", "pass"}};
            row(w, "안쪽 서비스가 믿는 것", "본인 R1", "머리글 위조", "직접 부름", "다른 서비스", "남의 R2");
            for (String[] way : ways) {
                String me = way[1]; String plain = switch (me) { case "inner" -> signed.url("/rentals/R2"); case "pass" -> pass.url("/rentals/R2"); default -> trust.url("/rentals/R2"); };
                String alone = me.equals("mtls") ? straight(ca.client(), tls) : "" + g.get(plain, "X-User-Id", "u2").status();
                String other = switch (me) { case "mtls" -> straight(ca.client(notice), tls); case "inner" -> "" + g.get(plain, "Authorization", toNotice).status();
                    case "pass" -> "" + g.get(plain, "Authorization", u2).status(); default -> "" + g.get(plain, "X-User-Id", "u2").status(); };
                String say = me.equals("raw") ? "u1" : "";      // 1번 방식에서는 앱이 머리글을 스스로 적어 보내요
                row(w, way[0], g.get("/" + me + "/rentals/R1", "Authorization", u1, "X-User-Id", say).status(), g.get("/" + me + "/rentals/R2", "Authorization", u1, "X-User-Id", "u2").status(), alone, other,
                        g.get("/" + me + "/rentals/R2", "Authorization", u1, "X-User-Id", say).status());
            }
            say("\n상호 TLS에서 인증서의 이름은 안 보면: 다른 서비스 %s", straight(ca.client(notice), loose));
            say("\n객체 권한을 안 보는 서비스: u1이 남의 R2를 불러요");
            for (String[] way : ways) row(new int[]{24, 6}, way[0], g.get("/" + way[1] + "/unchecked/R2", "Authorization", u1, "X-User-Id", "u1").status());
        }
    }
}
