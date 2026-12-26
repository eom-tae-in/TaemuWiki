package ride;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;

/** 우리 회사 밖의 로그인 제공자 흉내. 이 컴퓨터에서만 돌고, 이용자는 u1과 u2예요. */
@Boot @Import(PortalDoor.class)
public class Outside {
    /** 실험이 일부러 비트는 곳. 빈 글자면 바른 제공자예요. */
    public static volatile String bend = "";
    private static final ThreadLocal<Boolean> FAKE_KEY = ThreadLocal.withInitial(() -> false);

    @Bean @Order(1) SecurityFilterChain provider(HttpSecurity http) throws Exception {
        return http.oauth2AuthorizationServer(as -> {
                    http.securityMatcher(as.getEndpointsMatcher());
                    as.oidc(o -> o.userInfoEndpoint(u -> u.userInfoMapper(c -> new OidcUserInfo(Map.of("sub", bend.equals("userinfo") ? "u2" : c.getAuthorization().getPrincipalName())))));
                }).authorizeHttpRequests(a -> a.anyRequest().authenticated())
                .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
                .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(new LoginUrlAuthenticationEntryPoint("/login"), new MediaTypeRequestMatcher(MediaType.TEXT_HTML)))
                .build();
    }
    @Bean InMemoryRegisteredClientRepository clients() { return new InMemoryRegisteredClientRepository(client("seed", "x", "http://127.0.0.1:1/none", false)); }
    @Bean AuthorizationServerSettings settings() { return AuthorizationServerSettings.builder().build(); }   // 발급자 이름은 켜진 주소 그대로
    @Bean JWKSource<SecurityContext> jwks() {
        RSAKey real = Keys.newKey(), fake = new RSAKey.Builder(Keys.newKey()).keyID(real.getKeyID()).build();
        return (selector, context) -> selector.select(new JWKSet(FAKE_KEY.get() ? fake : real));
    }
    @Bean JwtEncoder encoder(JWKSource<SecurityContext> s) { var e = new NimbusJwtEncoder(s); return p -> { try { return e.encode(p); } finally { FAKE_KEY.set(false); } }; }
    @Bean JwtDecoder decoder(JWKSource<SecurityContext> s) { return OAuth2AuthorizationServerConfiguration.jwtDecoder(s); }
    @Bean OAuth2TokenCustomizer<JwtEncodingContext> twist() {
        return c -> {
            if (!"id_token".equals(c.getTokenType().getValue())) return;
            var claims = c.getClaims();
            switch (bend) {
                case "iss" -> claims.issuer("https://other.example.test");
                case "aud" -> claims.audience(List.of("other-app"));
                case "exp" -> claims.issuedAt(Instant.now().minusSeconds(3600)).expiresAt(Instant.now().minusSeconds(1800));
                case "nonce" -> claims.claim("nonce", "from-another-login");
                case "key" -> FAKE_KEY.set(true);
                default -> { }
            }
        };
    }

    public static RegisteredClient client(String id, String secret, String back, boolean consent) {
        return RegisteredClient.withId(id).clientId(id).clientSecret("{noop}" + secret)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC).authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(back).scope("openid").scope("profile")
                .clientSettings(ClientSettings.builder().requireProofKey(true).requireAuthorizationConsent(consent).build()).build();
    }
    public static void register(Web.Server provider, RegisteredClient client) { provider.get(InMemoryRegisteredClientRepository.class).save(client); }
    /** 주소에서 서버 이름을 떼고 길과 물음표 뒤만. */
    public static String path(String url) { URI u = URI.create(url); return u.getRawPath() + (u.getRawQuery() == null ? "" : "?" + u.getRawQuery()); }
}
