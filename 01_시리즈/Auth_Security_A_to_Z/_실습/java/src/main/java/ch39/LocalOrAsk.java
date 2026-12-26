package ch39;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import jakarta.servlet.DispatcherType;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.*;
import org.springframework.security.oauth2.server.authorization.token.*;
import org.springframework.security.oauth2.server.resource.introspection.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ride.*;

/** 같은 토큰을 서명만 보는 문, 매번 물어보는 문, 1초 기억하는 문에 내 봐요. */
public class LocalOrAsk {
    static final String WEB_KEY = random(), BILL_KEY = random(), API_KEY = random(), BILL = "https://billing.example.test";
    static String issuer; static final AtomicInteger ASKED = new AtomicInteger();

    @Boot @Import(Ride.class) static class Issuing {
        @Bean @Primary RegisteredClientRepository known() {
            return new InMemoryRegisteredClientRepository(client("ride-web", WEB_KEY, AuthorizationGrantType.AUTHORIZATION_CODE).redirectUri(CALLBACK).scope("openid").scope(READ).build(), client("bill-web", BILL_KEY, AuthorizationGrantType.AUTHORIZATION_CODE).redirectUri(CALLBACK).scope("openid").scope(READ).build(), client("rental-api", API_KEY, AuthorizationGrantType.CLIENT_CREDENTIALS).build());
        }
        static RegisteredClient.Builder client(String id, String secret, AuthorizationGrantType how) { return RegisteredClient.withId(id).clientId(id).clientSecret("{noop}" + secret).clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC).authorizationGrantType(how).clientSettings(ClientSettings.builder().requireProofKey(true).build()).tokenSettings(TokenSettings.builder().accessTokenTimeToLive(Duration.ofMinutes(5)).build()); }
        /** 앱마다 다른 API에 낼 토큰을 만들어요. */
        @Bean OAuth2TokenCustomizer<JwtEncodingContext> claims() { return c -> { if (OAuth2TokenType.ACCESS_TOKEN.equals(c.getTokenType())) { c.getJwsHeader().type("at+jwt"); c.getClaims().audience(List.of(c.getRegisteredClient().getClientId().equals("bill-web") ? BILL : API)); } }; }
    }

    @Boot @Import(Pages.class) static class Doors {
        // #region doors
        /** 서명, 기한, 발급자, 대상을 이 자리에서 봐요. */
        @Bean @Order(1) SecurityFilterChain local(HttpSecurity http) throws Exception {
            var jwt = NimbusJwtDecoder.withJwkSetUri(issuer + "/oauth2/jwks")
                    .validateType(false).build();
            jwt.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    new JwtTimestampValidator(), new JwtIssuerValidator(ISSUER),
                    new JwtClaimValidator<List<String>>("aud",
                            aud -> aud != null && aud.contains(API))));
            return http.securityMatcher("/local")
                    .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                    .oauth2ResourceServer(r -> r.jwt(j -> j.decoder(jwt))).build();
        }
        /** 인가 서버에 "아직 되나요?"를 물어요. */
        @Bean @Order(2) SecurityFilterChain ask(HttpSecurity http) throws Exception {
            return http.securityMatcher("/ask")
                    .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                    .oauth2ResourceServer(r -> r.opaqueToken(o -> o
                            .introspector(forUs(asking())))).build();
        }
        // #endregion
        @Bean @Order(3) SecurityFilterChain onlyActive(HttpSecurity http) throws Exception { return http.securityMatcher("/active").authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.opaqueToken(o -> o.introspector(asking()))).build(); }
        @Bean @Order(4) SecurityFilterChain remembered(HttpSecurity http) throws Exception { return http.securityMatcher("/cached").authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.opaqueToken(o -> o.introspector(remember(forUs(asking()), Duration.ofSeconds(1))))).build(); }
        @Bean @Order(0) SecurityFilterChain errors(HttpSecurity http) throws Exception { return http.securityMatcher(q -> q.getDispatcherType() == DispatcherType.ERROR).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }
    }
    static OpaqueTokenIntrospector asking() { var i = SpringOpaqueTokenIntrospector.withIntrospectionUri(issuer + "/oauth2/introspect").clientId("rental-api").clientSecret(API_KEY).build(); return t -> { ASKED.incrementAndGet(); return i.introspect(t); }; }

    // #region forus
    /** 살아 있어도 우리 API에 낼 토큰이 아니면 거절해요. */
    static OpaqueTokenIntrospector forUs(OpaqueTokenIntrospector next) {
        return token -> {
            var who = next.introspect(token);              // active가 아니면 예외
            List<String> aud = who.getAttribute("aud");
            if (aud == null || !aud.contains(API))
                throw new BadOpaqueTokenException("not for this API");
            return who;
        };
    }
    /** 좋다는 답만 잠깐 기억해요. 열쇠는 토큰이 아니라 해시예요. */
    static OpaqueTokenIntrospector remember(OpaqueTokenIntrospector next,
            Duration keep) {
        record Kept(OAuth2AuthenticatedPrincipal who, long until) { }
        var box = new ConcurrentHashMap<String, Kept>();
        return token -> {
            long now = System.nanoTime();
            var kept = box.get(s256(token));
            if (kept != null && now - kept.until() < 0) return kept.who();
            var who = next.introspect(token);
            box.put(s256(token), new Kept(who, now + keep.toNanos()));
            return who;                       // 진짜라면 크기 제한과 exp도 봐요
        };
    }
    // #endregion
    @RestController static class Pages { @GetMapping({"/local", "/ask", "/active", "/cached"}) String ok() { return "R1"; } }

    static final int[] W = {30, 16, 16, 18};
    static Web.Server api;
    static Object hit(String door, String token) { return api.caller().with(token).get(door).status(); }
    static void line(String when, String t) { row(W, when, hit("/local", t), hit("/ask", t), hit("/cached", t)); }
    static String login(Web.Server auth, String client) { var b = auth.caller(); PortalDoor.login(b, "u1"); var t = new Trip(client, CALLBACK, "openid " + READ); var f = t.swap(t.go(b).query("code")); f.remove("client_id"); return field(auth.caller().post("/oauth2/token", f, "Authorization", basic(client, client.equals("bill-web") ? BILL_KEY : WEB_KEY)).body(), "access_token"); }

    public static void main(String[] args) {
        var auth = Web.start(Issuing.class, "spring.main.allow-bean-definition-overriding=true"); issuer = auth.url("");
        try (var doors = Web.start(Doors.class)) {
            api = doors; String t = login(auth, "ride-web"), other = login(auth, "bill-web");
            row(W, "때", "서명만 보기", "매번 물어보기", "물어보고 1초 기억"); line("로그인한 직후", t);
            auth.caller().post("/oauth2/revoke", Map.of("token", t), "Authorization", basic("ride-web", WEB_KEY)); line("앱이 토큰을 끊은 직후", t); nap(1100); line("1초 뒤", t);

            int[] v = {30, 16, 16}; say(""); row(v, "청구 API용 토큰을 내면", "답"); row(v, "active만 봄", hit("/active", other)); row(v, "active와 대상을 봄", hit("/ask", other)); row(v, "서명과 대상을 봄", hit("/local", other));

            String live = login(auth, "ride-web"); hit("/local", live); hit("/ask", live); int n = 100; say(""); row(v, n + "번 부르는 동안", "한 번에(ms)", "인가 서버에 물음");
            for (String d : List.of("/local", "/ask", "/cached")) { ASKED.set(0); long at = System.nanoTime(); for (int i = 0; i < n; i++) hit(d, live); row(v, d.equals("/local") ? "서명만 보기" : d.equals("/ask") ? "매번 물어보기" : "물어보고 1초 기억", String.format("%.1f", (System.nanoTime() - at) / 1e6 / n), ASKED.get() + "번"); }

            var bcrypt = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(); String kept = bcrypt.encode(API_KEY); bcrypt.matches(API_KEY, kept); long at = System.nanoTime(); for (int i = 0; i < 20; i++) bcrypt.matches(API_KEY, kept); row(v, "참고: 앱 비밀값 견주기 한 번", String.format("%.1f", (System.nanoTime() - at) / 1e6 / 20), "bcrypt");

            nap(1100); auth.close(); say(""); row(W, "인가 서버가 멈추면", "서명만 보기", "매번 물어보기", "물어보고 1초 기억"); line("그 직후", live);
        } finally { auth.close(); }
    }
}
