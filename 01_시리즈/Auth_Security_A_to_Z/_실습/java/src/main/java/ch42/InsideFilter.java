package ch42;

import static kit.Kit.*;
import static ride.Ride.*;

import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.*;
import org.springframework.security.oauth2.server.resource.web.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import ride.*;

/** 토큰 글자가 Authentication이 되기까지의 세 자리를 따로 불러 보고, 어디서 멈추는지 적어요. */
public class InsideFilter {
    static final RSAKey KEY = Keys.newKey(), PARTNER = Keys.newKey();
    static final String PARTNER_ISSUER = "https://auth.partner.test";
    static JwtEncoder with(RSAKey k) { return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(k))); }
    /** 마지막으로 닿은 자리. */
    static final AtomicReference<String> AT = new AtomicReference<>("");

    static JwtDecoder decoder(RSAKey key, String issuer) {
        try {
            var d = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).signatureAlgorithm(SignatureAlgorithm.RS256).validateType(false).build();
            d.setJwtValidator(JwtValidators.createAtJwtValidator().issuer(issuer).audience(API).clientId(issuer.equals(ISSUER) ? CLIENT : "partner-app").build()); return d;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    @Boot @Import(Pages.class) static class Api {
        @Bean @Order(1) SecurityFilterChain watched(HttpSecurity http) throws Exception {
            var pull = new DefaultBearerTokenResolver(); var decode = decoder(KEY, ISSUER); var turn = new JwtAuthenticationConverter();
            return http.securityMatcher("/api/**").csrf(c -> c.disable()).sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(a -> a.requestMatchers(HttpMethod.GET, "/api/rentals").access((w, c) -> { AT.set("④ 인가 규칙"); return org.springframework.security.authorization.AuthorityAuthorizationManager.<Object>hasAuthority("SCOPE_rental.read").authorize(w, c); })
                            .requestMatchers("/api/prefix/none").hasAuthority("rental.read").requestMatchers("/api/prefix/role").hasRole("rental.read").requestMatchers("/api/prefix/scope").hasAuthority("SCOPE_rental.read").anyRequest().denyAll())
                    .oauth2ResourceServer(r -> r.bearerTokenResolver(q -> { AT.set("① 꺼내기"); return pull.resolve(q); })
                            .jwt(j -> j.decoder(t -> { AT.set("② 확인"); return decode.decode(t); }).jwtAuthenticationConverter(w -> { AT.set("③ 권한으로 바꾸기"); return turn.convert(w); })))
                    .build();
        }
        // #region issuers
        /** 믿는 발급자마다 확인하는 사람을 따로 둬요. 목록에 없으면 거절이에요. */
        static AuthenticationManagerResolver<HttpServletRequest> known(
                Converter<Jwt, Collection<GrantedAuthority>> partnerRights) {
            var ours = new JwtAuthenticationProvider(decoder(KEY, ISSUER));
            var theirs = new JwtAuthenticationProvider(
                    decoder(PARTNER, PARTNER_ISSUER));
            var turn = new JwtAuthenticationConverter();
            turn.setJwtGrantedAuthoritiesConverter(partnerRights);
            theirs.setJwtAuthenticationConverter(turn);
            Map<String, AuthenticationManager> trusted = Map.of(
                    ISSUER, ours::authenticate, PARTNER_ISSUER, theirs::authenticate);
            return new JwtIssuerAuthenticationManagerResolver(trusted::get);
        }
        // #endregion
        @Bean @Order(2) SecurityFilterChain naive(HttpSecurity http) throws Exception { return partner(http, "/naive/**", InsideFilter::asWritten); }
        @Bean @Order(3) SecurityFilterChain mapped(HttpSecurity http) throws Exception { return partner(http, "/mapped/**", InsideFilter::byTable); }
        static SecurityFilterChain partner(HttpSecurity http, String path, Converter<Jwt, Collection<GrantedAuthority>> rights) throws Exception {
            return http.securityMatcher(path).sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(a -> a.requestMatchers("/*/admin").hasRole("ADMIN").requestMatchers("/*/rentals").hasAuthority("SCOPE_rental.read").anyRequest().denyAll())
                    .oauth2ResourceServer(r -> r.authenticationManagerResolver(known(rights))).build();
        }
    }
    @RestController static class Pages { @GetMapping({"/api/rentals", "/api/prefix/*", "/naive/*", "/mapped/*"}) String ok() { return "ok"; } }

    // #region rights
    /** 협력사가 적은 글자를 그대로 우리 권한으로 삼아요. */
    static Collection<GrantedAuthority> asWritten(Jwt jwt) {
        return AuthorityUtils.createAuthorityList(
                jwt.getClaimAsStringList("groups"));
    }
    /** 우리가 적어 둔 표에 있는 것만 우리 권한으로 바꿔요. */
    static final Map<String, String> TABLE =
            Map.of("partner-support", "SCOPE_rental.read");
    static Collection<GrantedAuthority> byTable(Jwt jwt) {
        return AuthorityUtils.createAuthorityList(
                jwt.getClaimAsStringList("groups").stream()
                        .map(TABLE::get).filter(Objects::nonNull).toList());
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String raw = Mint.access(with(KEY), "u1", READ, RETURN); JwtDecoder decoder = decoder(KEY, ISSUER);
        // #region steps
        var bearer = new BearerTokenAuthenticationToken(raw);     // ① 꺼낸 글자
        Jwt jwt = decoder.decode(bearer.getToken());              // ② 확인을 마친 칸들
        var who = new JwtAuthenticationConverter().convert(jwt);  // ③ 스프링이 쓰는 모양
        // #endregion
        int[] w = {20, 32, 24}; row(w, "자리", "나온 것", "무엇이 들어 있나");
        row(w, "① 꺼내기", bearer.getClass().getSimpleName(), "인증됨 " + bearer.isAuthenticated());
        row(w, "② 확인", jwt.getClass().getSimpleName(), "sub " + jwt.getSubject() + ", scope 낱말 " + jwt.getClaimAsString("scope").split(" ").length + "개");
        row(w, "③ 권한으로 바꾸기", who.getClass().getSimpleName(), "인증됨 " + who.isAuthenticated());
        for (var a : who.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList()) row(w, "", "", a);

        try (var api = Web.start(Api.class)) {
            say(""); int[] v = {26, 22, 6, 24}; row(v, "보낸 것", "마지막으로 닿은 자리", "답", "답에 적힌 까닭");
            var key = with(KEY); var c = api.caller(); String good = "Bearer " + Mint.access(key, "u1", READ);
            show(v, "아무것도 없음", c.get("/api/rentals")); show(v, "Basic 자격", c.get("/api/rentals", "Authorization", "Basic eA==")); show(v, "Bearer 뒤가 빈 칸", c.get("/api/rentals", "Authorization", "Bearer "));
            show(v, "주소에 붙임", c.get("/api/rentals?access_token=" + good.substring(7)));
            show(v, "다른 키로 서명", c.get("/api/rentals", "Authorization", "Bearer " + Mint.access(with(PARTNER), "u1", READ))); show(v, "다른 API의 토큰", c.get("/api/rentals", "Authorization", "Bearer " + Mint.token(key, s -> s.audience = List.of("https://billing.example.test"))));
            show(v, "범위가 모자람", c.get("/api/rentals", "Authorization", "Bearer " + Mint.access(key, "u1", RETURN))); show(v, "맞는 토큰", c.get("/api/rentals", "Authorization", good));

            int[] p = {40, 8}; say(""); row(p, "규칙에 적은 글자", "답"); row(p, "hasAuthority(\"rental.read\")", api.caller().with(good).get("/api/prefix/none").status()); row(p, "hasRole(\"rental.read\")", api.caller().with(good).get("/api/prefix/role").status()); row(p, "hasAuthority(\"SCOPE_rental.read\")", api.caller().with(good).get("/api/prefix/scope").status());

            int[] x = {30, 16, 16}; say(""); row(x, "협력사 토큰의 groups", "그대로 옮김", "표로 바꿈");
            String fair = theirs("partner-support"), sly = theirs("partner-support", "ROLE_ADMIN");
            row(x, "partner-support", "대여 조회 " + hit(api, "/naive/rentals", fair), "대여 조회 " + hit(api, "/mapped/rentals", fair)); row(x, "partner-support, ROLE_ADMIN", "관리자 " + hit(api, "/naive/admin", sly), "관리자 " + hit(api, "/mapped/admin", sly));
            String stranger = Mint.token(with(PARTNER), s -> { s.issuer = "https://auth.stranger.test"; s.more = m -> m.claim("groups", List.of("partner-support")); }); row(x, "모르는 발급자", "대여 조회 " + hit(api, "/naive/rentals", stranger), "대여 조회 " + hit(api, "/mapped/rentals", stranger));
        }
    }
    static String theirs(String... groups) { return Mint.token(with(PARTNER), s -> { s.issuer = PARTNER_ISSUER; s.client = "partner-app"; s.sub = "p7"; s.more = m -> m.claim("groups", List.of(groups)); }); }
    static int hit(Web.Server api, String path, String token) { return api.caller().with(token).get(path).status(); }
    static void show(int[] v, String what, Web.Reply r) {
        String why = r.header("WWW-Authenticate"); var m = java.util.regex.Pattern.compile("error=\"([a-z_]+)\"").matcher(why);
        row(v, what, AT.getAndSet(""), r.status(), m.find() ? m.group(1) : why.startsWith("Bearer") ? "Bearer만" : "없음");
    }
}
