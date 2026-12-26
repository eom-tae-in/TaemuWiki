package study;

import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;
import static study.LabApp.*;

@Configuration(proxyBeanMethods = false)
class WebConfig {
    static final String LAB_PASSWORD = UUID.randomUUID().toString();

    @Bean
    PasswordEncoder passwords() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService people(PasswordEncoder passwords) {
        var user = User.withUsername("u1").password(passwords.encode(LAB_PASSWORD))
                .roles("USER").build();
        return new InMemoryUserDetailsManager(user);
    }

    @Bean @Order(2)
    SecurityFilterChain rentalApi(HttpSecurity http) throws Exception {
        var policy = new CorsConfiguration();
        policy.setAllowedOrigins(List.of(WEB));
        policy.setAllowedMethods(List.of("GET", "POST"));
        policy.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        policy.setAllowCredentials(false);
        var origins = new UrlBasedCorsConfigurationSource();
        origins.registerCorsConfiguration("/api/**", policy);
        return http.securityMatcher("/api/**")
                .cors(cors -> cors.configurationSource(origins))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(c -> c.disable())
                // This chain accepts only explicit bearer headers, never session cookies.
                .csrf(c -> c.disable())
                .authorizeHttpRequests(a -> a
                    .requestMatchers(HttpMethod.GET, "/api/tenants/*/rentals/*")
                        .hasAuthority("SCOPE_rental.read")
                    .requestMatchers(HttpMethod.POST, "/api/tenants/*/rentals/*/return-requests")
                        .hasAuthority("SCOPE_rental.return")
                    .anyRequest().denyAll())
                .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean @Order(3)
    SecurityFilterChain browser(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(a -> a
                    .requestMatchers(HttpMethod.GET, "/portal/csrf").permitAll()
                    .requestMatchers("/portal", "/portal/notice").authenticated()
                    .anyRequest().denyAll())
                .formLogin(f -> f.defaultSuccessUrl("/portal").permitAll())
                .logout(l -> l.logoutSuccessUrl("/login?logout").permitAll())
                .build();
    }
}
