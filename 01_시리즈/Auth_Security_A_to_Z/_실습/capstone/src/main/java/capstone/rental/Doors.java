package capstone.rental;

import capstone.contract.Contract;
import com.nimbusds.jose.jwk.source.*;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.net.URI;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.filter.OncePerRequestFilter;

/** 대여 서비스의 문 셋: 오류 화면, 서비스 알림, API. */
@Configuration
class Doors {
    @Bean @Order(0) SecurityFilterChain errors(HttpSecurity http) throws Exception {
        return http.securityMatcher(q -> q.getDispatcherType() == DispatcherType.ERROR)
                .authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
    }
    /** 이 문은 사람이 아니라 서명한 알림을 봐요. 검사는 EventApi가 해요. */
    @Bean @Order(1) SecurityFilterChain events(HttpSecurity http) throws Exception {
        return http.securityMatcher("/internal/events").csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
    }
    // #region api
    @Bean @Order(2) SecurityFilterChain api(HttpSecurity http, JwtDecoder decoder)
            throws Exception {
        String one = "/regions/*/rentals", in = "SCOPE_";
        return http.csrf(c -> c.disable())                  // 쿠키를 안 봐요
                .sessionManagement(s -> s
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new CannotTell(),
                        BearerTokenAuthenticationFilter.class)
                .oauth2ResourceServer(r -> r.jwt(j -> j.decoder(decoder)))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/map").permitAll()
                        .requestMatchers(HttpMethod.GET, one, one + "/*")
                        .hasAnyAuthority(in + Contract.READ, in + Contract.INSPECT)
                        .requestMatchers(HttpMethod.POST, one)
                        .hasAuthority(in + Contract.RENT)
                        .requestMatchers(HttpMethod.POST,
                                one + "/*/return-requests")
                        .hasAuthority(in + Contract.RETURN)
                        .requestMatchers(HttpMethod.GET, "/regions/*/compensations")
                        .hasAuthority(in + Contract.READ)
                        .requestMatchers("/regions/*/rent-open")
                        .hasAuthority(in + Contract.MANAGE)
                        .requestMatchers("/jobs", "/jobs/**")
                        .hasAuthority(in + Contract.WORK)
                        .requestMatchers("/delegations", "/delegations/**")
                        .hasAuthority(in + Contract.INSPECT)
                        .requestMatchers("/me/**").authenticated()
                        .anyRequest().denyAll())            // 안 적은 문은 닫힘
                .build();
    }
    // #endregion

    // #region keys
    /** 공개키를 한곳에서 기억해요. API와 알림이 같은 묶음을 봐요. */
    @Bean JWKSource<SecurityContext> keys(@Value("${ride.auth-url}") String auth)
            throws Exception {
        var http = new DefaultResourceRetriever(300, 300, 50_000); // 짧게 기다려요
        return JWKSourceBuilder.<SecurityContext>create(
                URI.create(auth + "/oauth2/jwks").toURL(), http)
                .rateLimited(5_000)                    // 처음 값은 30초에 한 번이에요
                .build();
    }
    @Bean JwtDecoder decoder(JWKSource<SecurityContext> keys, JdbcTemplate db,
            @Value("${ride.auth-url}") String auth) {
        var d = NimbusJwtDecoder.withJwkSource(keys)
                .jwtProcessorCustomizer(p -> p.setJWSTypeVerifier((t, c) -> { }))
                .build();
        var clock = new JwtTimestampValidator(Duration.ofSeconds(5));  // 처음은 60초
        clock.setAllowEmptyExpiryClaim(false);
        var apps = Set.of(Contract.MOBILE_APP, Contract.WEB_APP);
        var shape = JwtValidators.createAtJwtValidator().issuer(auth)
                .audience(Contract.API)
                .validators(v -> {
                    v.put("client_id", new JwtClaimValidator<Object>("client_id",
                            id -> id != null && apps.contains(id)));
                    v.put("exp", clock);
                }).build();
        d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(shape, t -> cut(db, t)));
        return d;
    }
    /** 끝난 로그인의 토큰이면, 서명과 기한이 맞아도 받지 않아요. */
    static OAuth2TokenValidatorResult cut(JdbcTemplate db, Jwt t) {
        String sid = t.getClaimAsString(Contract.SID);
        boolean ok = sid != null && db.queryForObject(
                "SELECT COUNT(*) FROM cut WHERE sid = ?", Integer.class, sid) == 0;
        return ok ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
    }
    // #endregion

    /** 확인할 수 없음(공개키를 못 받음)은 401이 아니라 503이에요. */
    static class CannotTell extends OncePerRequestFilter {
        @Override protected void doFilterInternal(HttpServletRequest q, HttpServletResponse r, FilterChain next) throws java.io.IOException, ServletException {
            try { next.doFilter(q, r); }
            catch (AuthenticationServiceException e) { r.setHeader("Retry-After", "5"); r.setStatus(503); }
        }
    }
}
