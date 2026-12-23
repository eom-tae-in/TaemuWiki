package cafe.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** 주문 창구. 출입증(JWT)만 받고, 아무것도 기억하지 않아요. */
@Configuration
@EnableMethodSecurity
public class ApiSecurityConfig {
    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http, SecurityProblemHandler problems) {
        return http.securityMatcher("/api/**", "/.well-known/oauth-protected-resource")
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/api/menus/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/members").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(problems).accessDeniedHandler(problems))
                .exceptionHandling(e -> e.authenticationEntryPoint(problems).accessDeniedHandler(problems))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(c -> c.disable())                                   // 쿠키를 안 보니 CSRF가 통하지 않아요
                .build();
    }
}
