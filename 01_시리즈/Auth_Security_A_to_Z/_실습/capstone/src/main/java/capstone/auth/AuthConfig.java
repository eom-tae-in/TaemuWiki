package capstone.auth;

import capstone.contract.Contract;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import jakarta.servlet.DispatcherType;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.*;
import org.springframework.security.oauth2.server.authorization.token.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.*;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;

@Configuration
class AuthConfig {
    @Bean @Order(0) SecurityFilterChain errors(HttpSecurity http) throws Exception {
        return http.securityMatcher(q -> q.getDispatcherType() == DispatcherType.ERROR)
                .authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
    }
    // #region protocol
    @Bean @Order(1) SecurityFilterChain protocol(HttpSecurity http,
            RegisteredClientRepository clients) throws Exception {
        return http.oauth2AuthorizationServer(as -> {
                    http.securityMatcher(as.getEndpointsMatcher());
                    as.oidc(Customizer.withDefaults());
                    as.clientAuthentication(c -> c          // 앱의 갱신
                            .authenticationConverter(new MobileRefresh.Converter())
                            .authenticationProvider(new MobileRefresh.Provider(clients)));
                })
                .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
                        new LoginUrlAuthenticationEntryPoint("/login"),
                        new MediaTypeRequestMatcher(MediaType.TEXT_HTML)))
                .build();
    }
    // #endregion
    // #region pages
    @Bean @Order(2) SecurityFilterChain pages(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(a -> a
                        .requestMatchers("/ops/**").hasRole("OPERATOR")
                        .requestMatchers("/social/login").permitAll()
                        .anyRequest().authenticated())
                .formLogin(Customizer.withDefaults())
                .csrf(c -> c.spa())
                .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        q -> q.getRequestURI().startsWith("/me/")
                                || q.getRequestURI().startsWith("/ops/")))
                .build();
    }
    // #endregion

    @Bean AuthorizationServerSettings settings(@Value("${ride.auth-url}") String me) { return AuthorizationServerSettings.builder().issuer(me).build(); }
    @Bean PasswordEncoder encoder() { return PasswordEncoderFactories.createDelegatingPasswordEncoder(); }
    @Bean UserDetailsService people(JdbcTemplate db) {
        return name -> db.query("SELECT secret, role, active FROM member WHERE id = ?", (r, n) -> User.withUsername(name).password(r.getString(1)).roles(r.getString(2)).disabled(!r.getBoolean(3)).build(), name)
                .stream().findFirst().orElseThrow(() -> new UsernameNotFoundException("없음"));
    }

    // #region clients
    @Bean RegisteredClientRepository clients(PasswordEncoder encoder,
            @Value("${ride.web-url}") String web,
            @Value("${ride.web-secret}") String secret,
            @Value("${ride.api-secret}") String apiSecret,
            @Value("${ride.access-seconds}") int seconds) {
        var tokens = TokenSettings.builder()
                .accessTokenTimeToLive(Duration.ofSeconds(seconds))
                .refreshTokenTimeToLive(Duration.ofDays(14))
                .reuseRefreshTokens(false).build();             // 갱신마다 새것
        var pkce = ClientSettings.builder().requireProofKey(true).build();
        var mobile = RegisteredClient.withId("mobile").clientId(Contract.MOBILE_APP)
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUri("https://app.example.test/callback")
                .scopes(s -> s.addAll(List.of("openid", Contract.READ, Contract.RETURN,
                        Contract.RENT, Contract.WORK)))
                .clientSettings(pkce).tokenSettings(tokens).build();
        var portal = RegisteredClient.withId("web").clientId(Contract.WEB_APP)
                .clientSecret(encoder.encode(secret))
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUri(web + "/login/oauth2/code/ride")
                .scopes(s -> s.addAll(List.of("openid", Contract.READ, Contract.RETURN,
                        Contract.MANAGE, Contract.INSPECT)))
                .clientSettings(pkce).tokenSettings(tokens).build();
        var api = RegisteredClient.withId("api").clientId("ride-rental-api")
                .clientSecret(encoder.encode(apiSecret))      // 물어보기만 해요
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS).build();
        return new InMemoryRegisteredClientRepository(mobile, portal, api);
    }
    // #endregion

    // #region claims
    /** 사람의 역할로 줄 수 있는 범위. 앱이 청해도 역할에 없으면 안 담아요. */
    static final Map<String, Set<String>> MAY = Map.of(
            "ROLE_RIDER", Set.of(Contract.READ, Contract.RETURN, Contract.RENT),
            "ROLE_TECH", Set.of(Contract.WORK),
            "ROLE_MANAGER", Set.of(Contract.READ, Contract.MANAGE),
            "ROLE_OPERATOR", Set.of(Contract.INSPECT));

    static Set<String> allowed(Authentication who, Set<String> asked) {
        var out = new LinkedHashSet<>(asked);
        out.removeIf(s -> who.getAuthorities().stream().noneMatch(a ->
                MAY.getOrDefault(a.getAuthority(), Set.of()).contains(s)));
        return out;
    }

    @Bean OAuth2TokenCustomizer<JwtEncodingContext> claims(KeyBook keys) {
        return c -> {
            c.getJwsHeader().keyId(keys.current());
            c.getClaims().claim(Contract.SID, c.getAuthorization().getId());
            if (!OAuth2TokenType.ACCESS_TOKEN.equals(c.getTokenType())) return;
            c.getJwsHeader().type("at+jwt");
            var scopes = allowed(c.getPrincipal(), c.getAuthorizedScopes());
            c.getClaims().id(UUID.randomUUID().toString())
                    .audience(new ArrayList<>(List.of(Contract.API)))  // 표에서 되읽혀요
                    .claim("scope", scopes)
                    .claim("client_id", c.getRegisteredClient().getClientId())
                    .claim("auth_time", Date.from(passwordAt(c)));
        };
    }
    /** 비밀번호를 넣은 때. 토큰을 갱신해도 이 시각은 안 바뀌어요. */
    static Instant passwordAt(JwtEncodingContext c) {
        return c.getPrincipal().getAuthorities().stream()
                .filter(FactorGrantedAuthority.class::isInstance)
                .map(a -> ((FactorGrantedAuthority) a).getIssuedAt())
                .max(Comparator.naturalOrder()).orElse(Instant.EPOCH);
    }
    // #endregion

    // #region generator
    /** 처음의 만들기는 공개 클라이언트에 갱신 토큰을 안 줘요. 이 줄이 그것을 바꿔요. */
    @Bean OAuth2TokenGenerator<?> generator(JwtEncoder encoder, JdbcTemplate db,
            OAuth2TokenCustomizer<JwtEncodingContext> claims) {
        var jwt = new JwtGenerator(encoder);
        jwt.setJwtCustomizer(claims);
        OAuth2TokenGenerator<OAuth2RefreshToken> refresh = c -> {
            if (!OAuth2TokenType.REFRESH_TOKEN.equals(c.getTokenType())) return null;
            var now = Instant.now();
            return new OAuth2RefreshToken(UUID.randomUUID() + "." + UUID.randomUUID(),
                    now, now.plus(c.getRegisteredClient().getTokenSettings()
                            .getRefreshTokenTimeToLive()));
        };
        return new DelegatingOAuth2TokenGenerator(jwt, refresh);
    }
    // #endregion
    @Bean JwtEncoder jwtEncoder(JWKSource<SecurityContext> keys) { return new NimbusJwtEncoder(keys); }
    @Bean JwtDecoder jwtDecoder(JWKSource<SecurityContext> keys) { return org.springframework.security.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration.jwtDecoder(keys); }
}
