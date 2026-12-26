package capstone.web;

import capstone.contract.Contract;
import com.nimbusds.jose.jwk.source.*;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.*;
import java.net.URI;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.*;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.registration.*;
import org.springframework.security.oauth2.client.web.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;

/** 화면 서버(BFF). 브라우저에는 세션 쿠키만 주고, 토큰은 여기 세션에 둬요. */
@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
public class WebServer {
    public static void main(String[] args) { SpringApplication.run(WebServer.class, args); }

    // #region registration
    @Bean ClientRegistrationRepository apps(@Value("${ride.auth-url}") String auth,
            @Value("${ride.web-secret}") String secret) {
        return new InMemoryClientRegistrationRepository(ClientRegistration
                .withRegistrationId("ride").clientId(Contract.WEB_APP)
                .clientSecret(secret)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .clientSettings(ClientRegistration.ClientSettings.builder()
                        .requireProofKey(true).build())    // 비밀값이 있어도 PKCE
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .scope("openid", Contract.READ, Contract.RETURN, Contract.MANAGE,
                        Contract.INSPECT)
                .issuerUri(auth).authorizationUri(auth + "/oauth2/authorize")
                .tokenUri(auth + "/oauth2/token").jwkSetUri(auth + "/oauth2/jwks")
                .userNameAttributeName("sub").build());
    }
    @Bean OAuth2AuthorizedClientRepository tokens() {      // 토큰은 이 기기의 세션에
        return new HttpSessionOAuth2AuthorizedClientRepository();
    }
    // #endregion
    @Bean OAuth2AuthorizedClientManager manager(ClientRegistrationRepository apps, OAuth2AuthorizedClientRepository tokens) {
        var m = new DefaultOAuth2AuthorizedClientManager(apps, tokens); m.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder().authorizationCode().refreshToken().build()); return m;
    }
    @Bean @Order(0) SecurityFilterChain errors(HttpSecurity http) throws Exception { return http.securityMatcher(q -> q.getDispatcherType() == DispatcherType.ERROR).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }
    @Bean @Order(1) SecurityFilterChain events(HttpSecurity http) throws Exception { return http.securityMatcher("/internal/events").csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }
    // #region chain
    @Bean @Order(2) SecurityFilterChain pages(HttpSecurity http, Sessions sessions,
            Goodbye goodbye) throws Exception {
        return http.authorizeHttpRequests(a -> a.requestMatchers("/", "/app.js")
                        .permitAll().anyRequest().authenticated())
                .oauth2Login(o -> o.successHandler((q, r, who) -> {
                    sessions.remember(((OidcUser) who.getPrincipal())
                            .getClaimAsString(Contract.SID), q.getSession());
                    r.sendRedirect("/");
                }))
                .csrf(c -> c.spa())
                .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives(
                        "default-src 'none'; script-src 'self'; connect-src 'self'; "
                        + "base-uri 'none'; frame-ancestors 'none'")))
                .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        q -> q.getRequestURI().startsWith("/bff/")))
                .logout(l -> l.logoutUrl("/bff/logout").addLogoutHandler(goodbye)
                        .logoutSuccessHandler((q, r, who) -> r.setStatus(204)))
                .build();
    }
    // #endregion

    // #region goodbye
    /** 인가 서버의 로그인도 끝내요. 안 그러면 다음 사람이 비밀번호 없이 들어와요. */
    @org.springframework.stereotype.Component
    static class Goodbye implements LogoutHandler {
        private final OAuth2AuthorizedClientRepository tokens;
        private final RestClient auth;
        Goodbye(OAuth2AuthorizedClientRepository tokens,
                @Value("${ride.auth-url}") String url,
                @Value("${ride.web-secret}") String secret) {
            this.tokens = tokens;
            var http = new JdkClientHttpRequestFactory();
            http.setReadTimeout(java.time.Duration.ofSeconds(2));
            auth = RestClient.builder().baseUrl(url).requestFactory(http)
                    .defaultHeaders(h -> h.setBasicAuth(Contract.WEB_APP, secret))
                    .build();
        }
        @Override public void logout(HttpServletRequest q, HttpServletResponse r,
                                     Authentication who) {
            OAuth2AuthorizedClient ours =
                    tokens.loadAuthorizedClient("ride", who, q);
            if (ours == null || ours.getRefreshToken() == null) return;
            var form = new LinkedMultiValueMap<String, String>();
            form.add("token", ours.getRefreshToken().getTokenValue());
            try { auth.post().uri("/oauth2/revoke").body(form).retrieve()
                    .toBodilessEntity(); }
            catch (RestClientException e) { /* 멈춘 날엔 이 화면만 */ }
        }
    }
    // #endregion

    // #region sessions
    /** 로그인 번호(sid)로 세션을 찾아요. 끝났다는 알림이 오면 닫아요. */
    @org.springframework.stereotype.Component
    static class Sessions {
        private final Map<String, HttpSession> open = new ConcurrentHashMap<>();
        void remember(String sid, HttpSession s) { open.put(sid, s); }
        void end(String sid) {
            var s = open.remove(sid);
            if (s != null) try { s.invalidate(); } catch (IllegalStateException e) { }
        }
    }
    // #endregion

    @RestController static class Bff {
        private final RestClient api; private final Sessions sessions; private final JwtDecoder events;
        Bff(@Value("${ride.api-url}") String api, @Value("${ride.auth-url}") String auth, Sessions s) throws Exception {
            var http = new JdkClientHttpRequestFactory(java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(1)).build()); http.setReadTimeout(java.time.Duration.ofSeconds(2));
            this.api = RestClient.builder().baseUrl(api).requestFactory(http).build(); sessions = s;
            var d = NimbusJwtDecoder.withJwkSource(JWKSourceBuilder.<SecurityContext>create(URI.create(auth + "/oauth2/jwks").toURL(), new DefaultResourceRetriever(300, 300, 50_000)).build()).jwtProcessorCustomizer(p -> p.setJWSTypeVerifier((t, c) -> { })).build();
            d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtTypeValidator(Contract.EVENT_TYPE), new JwtTimestampValidator(), new JwtIssuerValidator(auth), new JwtClaimValidator<List<String>>("aud", a -> a != null && a.contains(Contract.WEB)))); events = d;
        }
        // #region proxy
        /** 부를 수 있는 길을 하나씩 적어요. 주소를 받아 그대로 부르지 않아요. */
        @GetMapping("/bff/regions/{region}/rentals")
        ResponseEntity<String> list(@PathVariable String region,
                @RegisteredOAuth2AuthorizedClient("ride") OAuth2AuthorizedClient ours) {
            return call(ours, api.get().uri("/regions/{r}/rentals", region));
        }
        @PostMapping("/bff/regions/{region}/rentals/{id}/return-requests")
        ResponseEntity<String> giveBack(@PathVariable String region,
                @PathVariable String id,
                @RegisteredOAuth2AuthorizedClient("ride") OAuth2AuthorizedClient ours) {
            return call(ours, api.post()
                    .uri("/regions/{r}/rentals/{id}/return-requests", region, id));
        }
        private ResponseEntity<String> call(OAuth2AuthorizedClient ours,
                                            RestClient.RequestHeadersSpec<?> q) {
            return q.headers(h -> h.setBearerAuth(ours.getAccessToken().getTokenValue()))
                    .exchange((sent, got) -> ResponseEntity
                            .status(got.getStatusCode())
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(new String(got.getBody().readAllBytes(),
                                    java.nio.charset.StandardCharsets.UTF_8)));
        }
        // #endregion
        @GetMapping("/bff/me") Map<String, String> me(@AuthenticationPrincipal OidcUser who) { return Map.of("member", who.getSubject()); }
        /** 갱신이 거절되면 세션도 끝난 것이에요. */
        @ExceptionHandler ResponseEntity<Void> ended(ClientAuthorizationException e, HttpServletRequest q) { var s = q.getSession(false); if (s != null) s.invalidate(); return ResponseEntity.status(401).build(); }

        @PostMapping("/internal/events") ResponseEntity<Void> receive(@RequestBody String token) {
            try { events.decode(token).getClaimAsStringList(Contract.ENDED).forEach(sessions::end); return ResponseEntity.accepted().build(); }
            catch (BadJwtException e) { return ResponseEntity.status(401).build(); }
        }
        // ---- 화면 ----
        @GetMapping(value = "/", produces = "text/html;charset=UTF-8") String page() { return "<!doctype html><html lang=ko><title>자전거</title><h1>내 대여</h1><p id=who>로그인하지 않았어요</p><p><a id=login href=/oauth2/authorization/ride>로그인</a></p><ul id=list></ul><p><button id=bye hidden>로그아웃</button></p><p id=said role=status></p><script src=/app.js type=module></script></html>"; }
        @GetMapping(value = "/app.js", produces = "text/javascript;charset=UTF-8") ResponseEntity<String> script() { return ResponseEntity.ok(SCRIPT); }
        // #region page
        static final String SCRIPT = """
            const $ = (id) => document.getElementById(id);
            const csrf = () => decodeURIComponent(
              document.cookie.match(/XSRF-TOKEN=([^;]*)/)?.[1] ?? '');
            async function load() {
              const me = await fetch('/bff/me');
              if (me.status === 401) return;                // 로그인 단추를 보여 줘요
              $('who').textContent = (await me.json()).member;
              $('login').hidden = true;
              $('bye').hidden = false;
              const got = await fetch('/bff/regions/A/rentals');
              $('list').replaceChildren(...(await got.json()).map(row));
            }
            function row(r) {
              const li = document.createElement('li');
              li.textContent = `${r.bike} ${r.state} `;      // 글자로만 넣어요
              const b = document.createElement('button');
              b.textContent = '반납';
              b.onclick = () => giveBack(r.id);
              if (r.state === 'ACTIVE') li.append(b);   // 판단은 API가 해요
              return li;
            }
            async function giveBack(id) {
              const r = await fetch(`/bff/regions/A/rentals/${id}/return-requests`, {
                method: 'POST', headers: { 'X-XSRF-TOKEN': csrf() } });
              $('said').textContent = r.status === 202 ? '반납을 받았어요' : `오류 ${r.status}`;
              await load();
            }
            $('bye').onclick = async () => {
              await fetch('/bff/logout', {
                method: 'POST', headers: { 'X-XSRF-TOKEN': csrf() } });
              location.reload();
            };
            await load();
            """;
        // #endregion
    }
}
