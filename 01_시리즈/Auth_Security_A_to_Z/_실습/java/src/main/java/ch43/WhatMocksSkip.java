package ch43;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.source.*;
import java.util.*;
import java.util.function.Consumer;
import kit.Boot;
import kit.Web;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.*;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.*;
import org.springframework.security.oauth2.server.authorization.token.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.stereotype.Service;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.cors.*;
import ride.*;

/** 같은 서버에 결함을 하나씩 심고, 시험 종류마다 알아채는지 봐요. 브라우저 시험은 browser/43-real.mjs예요. */
public class WhatMocksSkip {
    static final RSAKey KEY = Keys.newKey(), STRANGER = Keys.newKey();

    /** 결함은 이름 하나로 골라요. 빈 글자면 바른 서버예요. */
    @Boot @Import({Book.class, Door.class, ErrorDoor.class}) public static class App {
        @Value("${lab.defect:}") String defect;
        @Value("${lab.web:https://web.example.test}") String web;
        @Value("${lab.password:}") String password;
        @Bean JWKSource<com.nimbusds.jose.proc.SecurityContext> jwks() { return new ImmutableJWKSet<>(new JWKSet(KEY)); }
        @Bean UserDetailsService people() { String p = password.isEmpty() ? PortalDoor.PASSWORD : password; return new InMemoryUserDetailsManager(User.withUsername("u1").password("{noop}" + p).roles("USER").build()); }
        CorsConfigurationSource origins() {
            var c = new CorsConfiguration(); c.setAllowedOrigins(List.of(defect.equals("cors") ? "https://old-web.example.test" : web)); c.setAllowedMethods(List.of("GET", "POST")); c.setAllowedHeaders(List.of("Authorization", "Content-Type")); return q -> c;
        }
        @Bean @Order(1) SecurityFilterChain issuer(HttpSecurity http) throws Exception {
            return http.oauth2AuthorizationServer(as -> { http.securityMatcher(as.getEndpointsMatcher()); as.oidc(Customizer.withDefaults()); }).cors(c -> c.configurationSource(origins())).authorizeHttpRequests(a -> a.anyRequest().authenticated())
                    .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(new LoginUrlAuthenticationEntryPoint("/login"), new MediaTypeRequestMatcher(MediaType.TEXT_HTML))).build();
        }
        @Bean AuthorizationServerSettings settings() { return AuthorizationServerSettings.builder().issuer(ISSUER).build(); }
        @Bean RegisteredClientRepository apps() {
            return new InMemoryRegisteredClientRepository(RegisteredClient.withId("web").clientId(CLIENT).clientAuthenticationMethod(ClientAuthenticationMethod.NONE).authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri(web + "/cb").scope("openid").scope(READ).clientSettings(ClientSettings.builder().requireProofKey(true).build()).build());
        }
        @Bean OAuth2TokenCustomizer<JwtEncodingContext> claims() {
            return c -> { if (!OAuth2TokenType.ACCESS_TOKEN.equals(c.getTokenType())) return; c.getJwsHeader().type("at+jwt"); c.getClaims().claim("client_id", CLIENT); if (!defect.equals("issue")) c.getClaims().audience(List.of(API)); };
        }
        @Bean JwtDecoder decoder() throws Exception {
            var d = NimbusJwtDecoder.withPublicKey(KEY.toRSAPublicKey()).signatureAlgorithm(SignatureAlgorithm.RS256).validateType(false).build();
            d.setJwtValidator(defect.equals("aud") ? JwtValidators.createDefaultWithValidators(new JwtIssuerValidator(ISSUER), new JwtTypeValidator("at+jwt")) : JwtValidators.createAtJwtValidator().issuer(ISSUER).audience(API).clientId(CLIENT).build());
            return defect.equals("key") ? new NoCheck() : d;
        }
        @Bean @Order(2) SecurityFilterChain api(HttpSecurity http) throws Exception {
            return http.securityMatcher("/api/**").cors(c -> c.configurationSource(origins())).csrf(c -> c.disable()).sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(a -> { if (defect.equals("scope")) a.anyRequest().authenticated(); else a.requestMatchers(HttpMethod.GET, "/api/rentals/*").hasAuthority("SCOPE_rental.read").anyRequest().denyAll(); })
                    .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build();
        }
        @Bean @Order(3) SecurityFilterChain login(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.requestMatchers("/portal/csrf").permitAll().anyRequest().authenticated()).formLogin(Customizer.withDefaults()).build(); }
    }
    /** 서명을 안 보고 읽기만 하는 고장 난 확인. */
    static class NoCheck implements JwtDecoder {
        @Override public Jwt decode(String t) { try { var j = com.nimbusds.jwt.SignedJWT.parse(t); var c = j.getJWTClaimsSet(); var b = Jwt.withTokenValue(t).header("alg", "RS256").subject(c.getSubject()).issuer(c.getIssuer()).audience(c.getAudience()).issuedAt(c.getIssueTime().toInstant()).expiresAt(c.getExpirationTime().toInstant()); if (c.getClaim("scope") != null) b.claim("scope", c.getClaim("scope")); return b.build(); } catch (java.text.ParseException e) { throw new BadJwtException("bad"); } }
    }
    @Service public static class Book {
        private final Map<String, String> owner = Map.of("R1", "u1", "R2", "u2");
        @Value("${lab.defect:}") String defect;
        public Optional<String> read(String id) {
            String who = SecurityContextHolder.getContext().getAuthentication().getName();
            return defect.equals("owner") || who.equals(owner.get(id)) ? Optional.of(id.equals("R1") ? "B17" : "B28") : Optional.empty();
        }
    }
    @RestController static class Door {
        private final Book book; Door(Book book) { this.book = book; }
        @GetMapping("/api/rentals/{id}") ResponseEntity<String> read(@PathVariable String id) { return ResponseEntity.of(book.read(id)); }
        @GetMapping("/portal/csrf") String csrf(org.springframework.security.web.csrf.CsrfToken t) { return t.getToken(); }
    }

    // #region kinds
    /** 1. 메서드만 불러요. 로그인한 사람은 우리가 자리에 앉혀요. */
    static boolean method(Web.Server s) {
        var book = s.get(Book.class);
        return as("u1", () -> book.read("R1").isPresent())
                && as("u2", () -> book.read("R1").isEmpty());
    }
    /** 2. 진짜 필터를 지나지만, 토큰 확인은 "됐다"고 쳐요. */
    static boolean mockUser(Web.Server s) throws Exception {
        var mvc = mvc(s);
        return code(mvc, get(R1).with(seat("u1", "SCOPE_rental.read"))) == 200
                && code(mvc, get(R1).with(seat("u2", "SCOPE_rental.read"))) == 404
                && code(mvc, get(R1).with(seat("u1", "SCOPE_other"))) == 403
                && code(mvc, get(R1)) == 401;
    }
    static RequestPostProcessor seat(String who, String right) {
        return jwt().jwt(j -> j.subject(who))
                .authorities(new SimpleGrantedAuthority(right));
    }
    /** 3. 우리가 서명한 토큰을 내요. 확인하는 코드가 진짜로 돌아요. */
    static boolean signed(Web.Server s) {
        return hit(s, Mint.access(OURS, "u1", READ)) == 200
                && hit(s, Mint.access(OURS, "u2", READ)) == 404
                && hit(s, Mint.access(OURS, "u1", "other")) == 403
                && hit(s, Mint.access(THEIRS, "u1", READ)) == 401
                && hit(s, Mint.token(OURS, t -> t.audience = List.of(BILL))) == 401;
    }
    /** 4. 로그인해서 받은 토큰을 내요. */
    static boolean issued(Web.Server s) {
        var browser = s.caller(); PortalDoor.login(browser, "u1");
        var trip = new Trip(CLIENT, WEB + "/cb", "openid " + READ);
        String body = s.caller().post("/oauth2/token",
                trip.swap(trip.go(browser).query("code"))).body();
        return hit(s, field(body, "access_token")) == 200
                && hit(s, field(body, "id_token")) == 401;
    }
    // #endregion
    static final String R1 = "/api/rentals/R1", BILL = "https://billing.example.test";
    static final JwtEncoder OURS = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(KEY))), THEIRS = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(STRANGER)));
    static boolean as(String who, java.util.function.BooleanSupplier work) {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(Jwt.withTokenValue("x").header("alg", "x").subject(who).build(), List.of())); try { return work.getAsBoolean(); } finally { SecurityContextHolder.clearContext(); }
    }
    static MockMvc mvc(Web.Server s) { return MockMvcBuilders.webAppContextSetup((WebApplicationContext) s.app()).apply(springSecurity()).build(); }
    static int code(MockMvc mvc, org.springframework.test.web.servlet.RequestBuilder q) throws Exception { return mvc.perform(q).andReturn().getResponse().getStatus(); }
    static int hit(Web.Server s, String token) { return s.caller().with(token).get(R1).status(); }

    static final String[][] DEFECTS = {{"", "결함 없음"}, {"owner", "소유자 확인이 빠짐"}, {"scope", "범위 규칙이 빠짐"}, {"key", "서명을 안 봄"}, {"aud", "대상을 안 봄"}, {"issue", "인가 서버가 대상을 안 적음"}, {"cors", "웹 화면의 출처를 안 적음"}};
    static String word(boolean passed, boolean clean) { return clean ? passed ? "통과" : "실패(시험이 틀림)" : passed ? "모름" : "알아챔"; }
    public static void main(String[] args) throws Exception {
        int[] w = {30, 12, 14, 16, 14}; row(w, "심은 결함", "메서드", "모의 사용자", "서명한 토큰", "발급된 토큰");
        for (String[] d : DEFECTS) try (var s = Web.start(App.class, "lab.defect=" + d[0])) { boolean c = d[0].isEmpty(); row(w, d[1], word(method(s), c), word(mockUser(s), c), word(signed(s), c), word(issued(s), c)); }
    }
}
