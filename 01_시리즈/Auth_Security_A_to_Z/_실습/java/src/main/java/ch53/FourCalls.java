package ch53;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import com.nimbusds.jose.jwk.RSAKey;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import kit.*;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.*;
import org.springframework.security.oauth2.server.authorization.token.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ride.*;

/** 대여 서비스와 보고서 배치가 정산 서비스를 불러요. 누구 자격으로 부르는지 네 가지로 견줘요. */
public class FourCalls {
    static final String POINT = "https://point.internal.test";
    static RSAKey signing; static volatile boolean narrow;

    /** 인가 서버. 서비스는 비밀번호 대신 인증서로 자기를 증명해요. */
    @Configuration @Import(Ride.class) static class Auth {
        @Bean RSAKey signingKey() { return signing; }
        // #region clients
        static RegisteredClient.Builder service(String name) {
            return RegisteredClient.withId(name).clientId(name)
                    .clientAuthenticationMethod(
                            ClientAuthenticationMethod.TLS_CLIENT_AUTH)
                    .authorizationGrantType(
                            AuthorizationGrantType.CLIENT_CREDENTIALS)
                    .clientSettings(ClientSettings.builder()
                            .x509CertificateSubjectDN("CN=" + name).build())
                    .tokenSettings(TokenSettings.builder()
                            .accessTokenTimeToLive(Duration.ofMinutes(1))
                            .x509CertificateBoundAccessTokens(true)   // 인증서에 묶기
                            .build());
        }
        @Bean @Primary RegisteredClientRepository known() {
            return new InMemoryRegisteredClientRepository(
                    Issuer.mobile().build(),
                    service("report-batch").scope("point.report").build(),
                    service("rental-service")
                            .authorizationGrantType(
                                    AuthorizationGrantType.TOKEN_EXCHANGE)
                            .scope("point.read").scope("point.spend")
                            .scope("point.report").build());
        }
        // #endregion
        // #region narrow
        /** 바꿔 줄 범위마다, 원래 토큰에 있어야 하는 범위. */
        static final Map<String, String> NEEDS = Map.of(
                "point.read", "rental.read",
                "point.report", "rental.read",
                "point.spend", "rental.return");

        static void noMoreThanAsked(JwtEncodingContext ctx) {
            var had = ctx.getAuthorization().getAuthorizedScopes();
            for (String want : ctx.getAuthorizedScopes())
                if (!had.contains(NEEDS.get(want)))
                    throw new OAuth2AuthenticationException("invalid_scope");
        }
        // #endregion
        @Bean OAuth2TokenCustomizer<JwtEncodingContext> claims() {
            return ctx -> {
                if (!OAuth2TokenType.ACCESS_TOKEN.equals(ctx.getTokenType())) return;
                String client = ctx.getRegisteredClient().getClientId();
                if (narrow && AuthorizationGrantType.TOKEN_EXCHANGE.equals(ctx.getAuthorizationGrantType())) noMoreThanAsked(ctx);
                ctx.getJwsHeader().type("at+jwt");
                ctx.getClaims().audience(new ArrayList<>(List.of(client.equals(CLIENT) ? API : POINT))).claim("client_id", client);
            };
        }
    }

    /** 정산 서비스. 상호 TLS로 들어온 서비스만 받고, 그 위에서 토큰을 또 봐요. */
    @Boot @Import(ErrorDoor.class) static class Point {
        // #region point
        static final Map<String, Integer> POINTS = Map.of("u1", 320, "u2", 90);
        static final Map<String, String> MANAGES = Map.of("m1", "A");

        @RestController static class Api {
            @PreAuthorize("hasAuthority('SCOPE_point.read')")
            @GetMapping("/points/mine")
            int mine(@AuthenticationPrincipal Jwt who) {
                return found(POINTS.get(who.getSubject()));
            }
            @PreAuthorize("hasAuthority('SCOPE_point.report')")
            @GetMapping("/points/regions/{region}")
            int region(@PathVariable String region,
                       @AuthenticationPrincipal Jwt who) {
                boolean itself = who.getSubject()          // 서비스 자기 자신의 토큰
                        .equals(who.getClaimAsString("client_id"));
                boolean manager = region.equals(MANAGES.get(who.getSubject()));
                return found(itself || manager ? 410 : null);
            }
            static int found(Integer value) {
                if (value == null)
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND);
                return value;
            }
        }
        // #endregion
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
            return http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build();
        }
        @Bean JwtDecoder decoder(org.springframework.core.env.Environment env) throws Exception {
            var decoder = NimbusJwtDecoder.withPublicKey(signing.toRSAPublicKey()).validateType(false).build();
            decoder.setJwtValidator(env.getProperty("lab.bound", Boolean.class) ? bound() : plain()); return decoder;
        }
        // #region bound
        static OAuth2TokenValidator<Jwt> plain() {
            return JwtValidators.createAtJwtValidator()
                    .issuer(ISSUER).audience(POINT)
                    .validators(v -> v.put("client_id", jwt ->     // 부를 수 있는 둘
                            Set.of("rental-service", "report-batch")
                                    .contains(jwt.getClaimAsString("client_id"))
                                    ? OAuth2TokenValidatorResult.success()
                                    : OAuth2TokenValidatorResult.failure(
                                            new OAuth2Error("invalid_token"))))
                    .build();
        }
        /** 위의 검증에 "묶인 인증서와 지금 인증서가 같은가"를 더해요. */
        static OAuth2TokenValidator<Jwt> bound() {
            return JwtValidators.createDefaultWithValidators(
                    List.of(new JwtTypeValidator("at+jwt"), plain()));
        }
        // #endregion
    }

    static String[] tls(Path mine, String client) {
        return new String[]{"server.ssl.key-store=" + mine, "server.ssl.key-store-password=" + Tls.PASSWORD, "server.ssl.key-alias=it", "server.ssl.trust-store=" + mine,
                "server.ssl.trust-store-password=" + Tls.PASSWORD, "server.ssl.client-auth=" + client, "spring.main.allow-bean-definition-overriding=true"};
    }
    static String[] with(String[] a, String more) { var all = new ArrayList<>(List.of(a)); all.add(more); return all.toArray(String[]::new); }

    // #region exchange
    /** 사람의 토큰을 정산 서비스용 토큰으로 바꿔요. 내가 대신한다는 것도 적어요. */
    static Web.Reply exchange(Web.Caller auth, String person, String mine,
                              String scope) {
        String access = "urn:ietf:params:oauth:token-type:access_token";
        return auth.post("/oauth2/token", Map.of(
                "grant_type", "urn:ietf:params:oauth:grant-type:token-exchange",
                "client_id", "rental-service",
                "subject_token", person, "subject_token_type", access,
                "actor_token", mine, "actor_token_type", access,
                "scope", scope));
    }
    static Web.Reply itself(Web.Caller auth, String name, String scope) {
        return auth.post("/oauth2/token", Map.of("grant_type",
                "client_credentials", "client_id", name, "scope", scope));
    }
    // #endregion
    static String token(Web.Reply r) { return field(r.body(), "access_token"); }
    static String ask(Web.Caller c, String token, String path) {
        try { return "" + (token == null ? c.get(path) : c.with(token).get(path)).status(); } catch (IllegalStateException e) { return "연결 거절"; }
    }
    /** 토큰의 주인, 대신하는 쪽, 대상을 한 줄로. */
    static String who(String jwt) throws Exception {
        var c = com.nimbusds.jwt.JWTParser.parse(jwt).getJWTClaimsSet(); var act = c.getJSONObjectClaim("act"); var cnf = c.getJSONObjectClaim("cnf");
        return "sub=" + c.getSubject() + "  act=" + (act == null ? "없음" : act.get("sub")) + "\n    aud=" + c.getAudience().getFirst().replace("https://", "") + "  scope=" + c.getClaim("scope") + "  묶음=" + (cnf == null ? "없음" : "인증서");
    }

    public static void main(String[] args) throws Exception {
        Tls.hosts("auth.internal.test", "point.internal.test"); signing = Keys.newKey();
        var ca = Tls.ca("사내 인증 기관"); Path authStore = ca.issue("auth.internal.test", 30), pointStore = ca.issue("point.internal.test", 30);
        var rental = ca.client(ca.issue("rental-service", 30)); var batch = ca.client(ca.issue("report-batch", 30)); var notice = ca.client(ca.issue("notice", 30)); var nobody = ca.client();
        try (var auth = Web.start(Auth.class, tls(authStore, "want")); var plain = Web.start(Point.class, with(tls(pointStore, "need"), "lab.bound=false")); var bound = Web.start(Point.class, with(tls(pointStore, "need"), "lab.bound=true"))) {
            String at = "https://auth.internal.test:" + auth.port(), pt = "https://point.internal.test:" + bound.port(), loose = "https://point.internal.test:" + plain.port();
            var authRental = new Web.Caller(at, rental); var authBatch = new Web.Caller(at, batch);
            java.util.function.BiFunction<String, String, String> login = (who, scope) -> { var phone = new Web.Caller(at, nobody); PortalDoor.login(phone, who); var t = new Trip(CLIENT, CALLBACK, scope); return token(phone.post("/oauth2/token", t.swap(t.go(phone).query("code")))); };
            String u1 = login.apply("u1", "rental.read"), m1 = login.apply("m1", "rental.read");
            String batchOwn = token(itself(authBatch, "report-batch", "point.report")), rentalOwn = token(itself(authRental, "rental-service", "point.report"));
            String forU1 = token(exchange(authRental, u1, rentalOwn, "point.read")), forM1 = token(exchange(authRental, m1, rentalOwn, "point.report"));
            say("토큰에 적힌 것");
            for (String[] t : new String[][]{{"u1의 원래 토큰", u1}, {"배치 자신의 토큰", batchOwn}, {"u1을 대신하는 토큰", forU1}}) say("  %s\n    %s", t[0], who(t[1]));

            int[] w = {40, 12, 12}; say(""); row(w, "정산 서비스를 부르는 방법", "내 포인트", "A 지역 합계");
            Object[][] calls = {{"1. 배치: 자기 토큰", batch, batchOwn}, {"2. 대여: u1의 토큰을 그대로", rental, u1}, {"3. 대여: u1을 대신하는 토큰", rental, forU1}, {"4. 대여: 인증서만, 토큰 없이", rental, null}, {"   인증서 없이 u1을 대신하는 토큰", nobody, forU1}};
            for (var c : calls) { var from = new Web.Caller(pt, (javax.net.ssl.SSLContext) c[1]); row(w, c[0], ask(from, (String) c[2], "/points/mine"), ask(from, (String) c[2], "/points/regions/A")); }

            say(""); row(w, "알림 서비스가 훔쳐 자기 인증서로 냄", "내 포인트", "");
            row(w, "at+jwt 검증기만", ask(new Web.Caller(loose, notice), forU1, "/points/mine"), ""); row(w, "묶인 인증서까지 확인", ask(new Web.Caller(pt, notice), forU1, "/points/mine"), "");

            say(""); row(w, "A 관리자 m1이 보고서 화면에서", "A 지역", "B 지역"); var from = new Web.Caller(pt, rental);
            row(w, "화면 서버가 자기 만능 토큰으로 부름", ask(from, rentalOwn, "/points/regions/A"), ask(from, rentalOwn, "/points/regions/B"));
            row(w, "화면 서버가 m1을 대신해서 부름", ask(from, forM1, "/points/regions/A"), ask(from, forM1, "/points/regions/B"));

            int[] v = {52, 26}; say(""); row(v, "토큰 바꾸기를 부탁", "인가 서버의 답");
            var x = authBatch.post("/oauth2/token", Map.of("grant_type", "urn:ietf:params:oauth:grant-type:token-exchange", "client_id", "report-batch", "subject_token", u1, "subject_token_type", "urn:ietf:params:oauth:token-type:access_token", "scope", "point.report"));
            row(v, "배치가 u1의 토큰을 바꾸려 함", x.status() + " " + field(x.body(), "error"));
            var wide = exchange(authRental, u1, rentalOwn, "point.spend"); row(v, "읽기만 허락한 u1의 토큰으로 point.spend(처음 값)", wide.status() + (wide.status() == 200 ? " 넓어진 토큰" : ""));
            narrow = true; wide = exchange(authRental, u1, rentalOwn, "point.spend"); row(v, "같은 부탁, 원래 범위와 견주게 한 뒤", wide.status() + " " + field(wide.body(), "error"));
            var ok = exchange(authRental, u1, rentalOwn, "point.read"); row(v, "point.read는 그대로", ok.status());
        }
    }
}
