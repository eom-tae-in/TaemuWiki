package ride;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** /api/**의 문. 머리글로 온 액세스 토큰만 받아요. */
@Configuration(proxyBeanMethods = false)
public class ApiDoor {
    // #region chain
    @Bean @Order(2)
    public SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http.securityMatcher("/api/**")
                .cors(c -> c.configurationSource(origins()))
                .sessionManagement(s -> s
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(c -> c.disable())
                .csrf(c -> c.disable())      // 쿠키를 자격으로 받지 않아서 꺼요
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/api/tenants/*/rentals/*")
                            .hasAuthority("SCOPE_rental.read")
                        .requestMatchers(HttpMethod.POST,
                                "/api/tenants/*/rentals/*/return-requests")
                            .hasAuthority("SCOPE_rental.return")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
                .build();
    }
    // #endregion

    static UrlBasedCorsConfigurationSource origins() {
        var policy = new CorsConfiguration();
        policy.setAllowedOrigins(List.of(Ride.WEB));
        policy.setAllowedMethods(List.of("GET", "POST"));
        policy.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        policy.setAllowCredentials(false);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", policy);
        return source;
    }
}
