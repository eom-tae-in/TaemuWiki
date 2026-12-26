package ch48;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import kit.Boot;
import kit.Web;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.oauth2.client.*;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.registration.*;
import org.springframework.security.oauth2.client.web.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.*;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.cors.CorsConfiguration;
import ride.*;

/** BFF: 브라우저에는 세션만, 토큰은 서버에. 인가 서버는 따로 켜져요. SPA용 화면과 대여 API도 여기 있어요. */
public class Bff {
    static final String SECRET = random();

    @Boot @Import({Issuer.class, PortalDoor.class, Keys.class, ErrorDoor.class}) static class Auth {
        @Bean @Primary InMemoryRegisteredClientRepository apps() {   // 돌아올 주소는 웹 서버의 포트를 안 뒤에 적어요
            return new InMemoryRegisteredClientRepository(Issuer.mobile().build());
        }
        @Bean WebServerFactoryCustomizer<TomcatServletWebServerFactory> inside() { return Bff.inside(); }
        @Bean @Primary UserDetailsService people(Environment env) { return new InMemoryUserDetailsManager(User.withUsername("u1").password("{noop}" + env.getProperty("lab.password", PortalDoor.PASSWORD)).roles("USER").build()); }
        @Bean @Order(1) SecurityFilterChain issuer(HttpSecurity http) throws Exception {      // SPA가 토큰을 직접 받게 출처를 열어요
            http.oauth2AuthorizationServer(as -> { http.securityMatcher(as.getEndpointsMatcher()); as.oidc(Customizer.withDefaults()); });
            return http.cors(c -> c.configurationSource(q -> open(q))).authorizeHttpRequests(a -> a.anyRequest().authenticated()).exceptionHandling(e -> e.authenticationEntryPoint(new org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint("/login"))).build();
        }
    }
    /** 서버끼리만 부르는 문을 하나 더 열어요. 브라우저는 이 포트를 몰라요. */
    static WebServerFactoryCustomizer<TomcatServletWebServerFactory> inside() { return f -> { var c = new org.apache.catalina.connector.Connector(); c.setPort(0); c.setProperty("address", "127.0.0.1"); f.addAdditionalConnectors(c); }; }
    static String inner(ApplicationContext app) { return "http://127.0.0.1:" + ((TomcatWebServer) ((ServletWebServerApplicationContext) app).getWebServer()).getTomcat().getService().findConnectors()[1].getLocalPort(); }
    static CorsConfiguration open(HttpServletRequest q) { var c = new CorsConfiguration(); c.setAllowedOriginPatterns(List.of("https://web.example.test:*")); c.setAllowedMethods(List.of("GET", "POST")); c.setAllowedHeaders(List.of("Authorization")); return c; }

    @Boot @Import(ErrorDoor.class) static class App {
        @Bean(destroyMethod = "close") Web.Server auth(Environment env) {
            var p = new ArrayList<>(List.of("spring.main.allow-bean-definition-overriding=true", "server.servlet.session.cookie.name=AUTH"));
            for (String k : List.of("server.ssl.key-store", "server.ssl.key-store-password", "server.ssl.key-store-type", "lab.password")) if (env.getProperty(k) != null) p.add(k + "=" + env.getProperty(k));
            return Web.start(Auth.class, p.toArray(String[]::new));
        }
        @Bean WebServerFactoryCustomizer<TomcatServletWebServerFactory> inside() { return Bff.inside(); }
        static String outer(Web.Server auth, Environment env) { return env.getProperty("lab.auth") == null ? "http://127.0.0.1:" + auth.port() : "https://" + env.getProperty("lab.auth") + ":" + auth.port(); }

        // #region registration
        /** 우리 서버가 인가 서버에 자기를 알리는 값. 비밀값은 서버에만 있어요. */
        @Bean ClientRegistrationRepository apps(Web.Server auth, Environment env) {
            String browser = outer(auth, env), server = inner(auth.app());
            return new InMemoryClientRegistrationRepository(
                    ClientRegistration.withRegistrationId("ride")
                    .clientId("ride-web").clientSecret(SECRET)
                    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                    .scope("openid", READ)
                    .authorizationUri(browser + "/oauth2/authorize")  // 브라우저가 가요
                    .tokenUri(server + "/oauth2/token")               // 서버가 불러요
                    .jwkSetUri(server + "/oauth2/jwks")
                    .issuerUri(ISSUER).userNameAttributeName("sub").build());
        }
        // #endregion
        // #region shelf
        /** 받은 토큰을 어디에 둘지. 세션에 두면 기기마다 따로예요. */
        @Bean OAuth2AuthorizedClientRepository tokens(
                ClientRegistrationRepository apps,
                @Value("${lab.shelf:session}") String shelf) {
            if (shelf.equals("session"))
                return new HttpSessionOAuth2AuthorizedClientRepository();
            return new AuthenticatedPrincipalOAuth2AuthorizedClientRepository(
                    new InMemoryOAuth2AuthorizedClientService(apps));   // 처음 값
        }
        // #endregion
        // #region chain
        @Bean @Order(2) SecurityFilterChain bff(HttpSecurity http,
                OAuth2AuthorizedClientRepository tokens) throws Exception {
            return http.securityMatcher("/bff/**", "/ssr", "/oauth2/**", "/login/**")
                    .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                    .oauth2Login(Customizer.withDefaults())      // 코드와 토큰은 서버가
                    .csrf(c -> c.spa())                          // 쿠키로 오니 필요해요
                    .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
                            new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                            q -> q.getRequestURI().startsWith("/bff/")))
                    .logout(l -> l.logoutUrl("/bff/logout")
                            .addLogoutHandler((q, r, who) ->     // 토큰도 지워요
                                    tokens.removeAuthorizedClient("ride", who, q, r))
                            .logoutSuccessHandler((q, r, who) -> r.setStatus(204)))
                    .build();
        }
        // #endregion
        @Bean @Order(1) SecurityFilterChain api(HttpSecurity http, Web.Server auth) throws Exception {
            var d = NimbusJwtDecoder.withJwkSetUri(inner(auth.app()) + "/oauth2/jwks").validateType(false).build(); d.setJwtValidator(JwtValidators.createAtJwtValidator().issuer(ISSUER).audience(API).clientId("ride-web").build());
            var spa = NimbusJwtDecoder.withJwkSetUri(inner(auth.app()) + "/oauth2/jwks").validateType(false).build(); spa.setJwtValidator(JwtValidators.createAtJwtValidator().issuer(ISSUER).audience(API).clientId(CLIENT).build());
            return http.securityMatcher("/api/**").cors(c -> c.configurationSource(q -> open(q))).csrf(c -> c.disable()).sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).authorizeHttpRequests(a -> a.anyRequest().authenticated())
                    .oauth2ResourceServer(r -> r.jwt(j -> j.decoder(t -> { try { return d.decode(t); } catch (JwtException e) { return spa.decode(t); } }))).build();
        }
        @Bean @Order(3) SecurityFilterChain pages(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.requestMatchers("/app", "/spa").permitAll().anyRequest().denyAll()).build(); }

        /** 웹 서버가 켜지면 돌아올 주소를 인가 서버에 적어요. */
        @EventListener void ready(WebServerInitializedEvent e) {
            if (e.getApplicationContext().getParent() != null) return;
            var env = e.getApplicationContext().getEnvironment(); String here = (env.getProperty("lab.auth") == null ? "http://127.0.0.1:" : "https://web.example.test:") + e.getWebServer().getPort(); var auth = e.getApplicationContext().getBean(Web.Server.class); var book = auth.get(InMemoryRegisteredClientRepository.class);
            book.save(RegisteredClient.withId("web").clientId("ride-web").clientSecret("{noop}" + SECRET).clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC).authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE).authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN).redirectUri(here + "/login/oauth2/code/ride").scope("openid").scope(READ).clientSettings(ClientSettings.builder().requireProofKey(false).build()).build());
            book.save(Issuer.mobile().redirectUris(u -> { u.clear(); u.add(here + "/spa"); }).build());
        }
        @Bean Pages pageSet(Web.Server auth, Environment env) { return new Pages(outer(auth, env)); }
        @Bean Proxy proxy(ApplicationContext app) { return new Proxy(app); }
        @Bean Rental rental() { return new Rental(); }
    }

    @RestController static class Rental { @GetMapping("/api/rentals/{id}") String rental(@PathVariable String id) { return "B17"; } }

    @RestController static class Proxy {
        final ApplicationContext app; Proxy(ApplicationContext a) { app = a; }
        RestClient api() { return RestClient.create(inner(app)); }
        // #region proxy
        /** 세션을 확인한 뒤 서버가 가진 토큰으로 API를 불러요. 부를 곳은 정해져 있어요. */
        @GetMapping("/bff/rentals/{id}")
        String rental(
                @RegisteredOAuth2AuthorizedClient("ride") OAuth2AuthorizedClient ours,
                @PathVariable String id) {
            String token = ours.getAccessToken().getTokenValue();
            return api().get().uri("/api/rentals/{id}", id)
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve().body(String.class);
        }
        // #endregion
        @PostMapping("/bff/rentals/{id}/return-requests") String giveBack(@PathVariable String id) { return "accepted"; }
        @GetMapping(value = "/ssr", produces = "text/html;charset=UTF-8") String ssr(@RegisteredOAuth2AuthorizedClient("ride") OAuth2AuthorizedClient ours) { return "<p id=bike>" + rental(ours, "R1") + "</p>"; }
        @GetMapping("/bff/fingerprint") String finger(@RegisteredOAuth2AuthorizedClient("ride") OAuth2AuthorizedClient ours) { return s256(ours.getAccessToken().getTokenValue()); }
    }

    @RestController static class Pages {
        final String auth; Pages(String a) { auth = a; }
        // #region bffpage
        /** BFF의 화면. 토큰이라는 말이 없어요. */
        static final String BFF = """
            const r = await fetch('/bff/rentals/R1');
            if (r.status === 401) location = '/oauth2/authorization/ride';
            else show(await r.text());
            """;
        // #endregion
        // #region spapage
        /** 토큰을 직접 드는 화면. keep이 local이면 저장소에, memory면 변수에만 둬요. */
        static final String SPA = """
            const q = new URLSearchParams(location.search), back = location.origin + '/spa';
            const keep = sessionStorage.keep ??= q.get('keep');
            let token = keep === 'local' ? localStorage.token : undefined;   // 여기가 달라요
            if (!token && q.has('code') && q.get('state') === sessionStorage.state) {
              const body = new URLSearchParams({ grant_type: 'authorization_code',
                code: q.get('code'), redirect_uri: back, client_id: 'ride-mobile',
                code_verifier: sessionStorage.verifier });
              const got = await fetch(AUTH + '/oauth2/token', { method: 'POST', body });
              token = (await got.json()).access_token;
              if (keep === 'local') localStorage.token = token;
              history.replaceState(null, '', '/spa');             // 주소에서 코드를 지워요
            }
            if (token) await load(); else await login();
            async function load() {
              const headers = { Authorization: 'Bearer ' + token };
              const r = await fetch(API + '/api/rentals/R1', { headers });
              r.ok ? show(await r.text()) : show('error ' + r.status);
            }
            """;
        // #endregion
        static final String LOGIN = """
            async function login() {
              const b64 = b => btoa(String.fromCharCode(...new Uint8Array(b))).replace(/\\+/g, '-').replace(/\\//g, '_').replace(/=/g, '');
              const verifier = b64(crypto.getRandomValues(new Uint8Array(32))), state = b64(crypto.getRandomValues(new Uint8Array(16)));
              sessionStorage.verifier = verifier; sessionStorage.state = state;
              const hash = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier));
              location = AUTH + '/oauth2/authorize?' + new URLSearchParams({ response_type: 'code', client_id: 'ride-mobile', redirect_uri: back, scope: 'openid rental.read', state, code_challenge: b64(hash), code_challenge_method: 'S256' });
            }
            window.reload = load;
            """;
        String page(String script) { return "<!doctype html><meta charset=utf-8><p id=bike>-</p><script type=module>const AUTH='" + auth + "', API='https://api.example.test:'+location.port; function show(t) { document.querySelector('#bike').textContent = t; }\n" + script + "</script>"; }
        @GetMapping(value = "/app", produces = "text/html;charset=UTF-8") String app() { return page(BFF); }
        @GetMapping(value = "/spa", produces = "text/html;charset=UTF-8") String spa() { return page(SPA + LOGIN); }
    }
}
