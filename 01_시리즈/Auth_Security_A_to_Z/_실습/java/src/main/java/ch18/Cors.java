package ch18;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import kit.Boot;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

/** 같은 API를 세 가지 CORS 설정으로 열어 둔 서버. browser/18-cors가 여러 출처의 페이지에서 불러요. */
@Boot @RestController
public class Cors {
    static final AtomicInteger RAN = new AtomicInteger();                  // 컨트롤러가 실제로 돈 횟수
    @Bean UserDetailsService people(Environment env) { return new InMemoryUserDetailsManager(User.withUsername("u1").password("{noop}" + env.getProperty("lab.password", UUID.randomUUID().toString())).build()); }

    // #region list
    /** 이름을 적은 출처만 읽게 해 줘요. */
    static CorsConfigurationSource only(String origin) {
        var c = new CorsConfiguration();
        c.setAllowedOrigins(List.of(origin));
        c.setAllowedMethods(List.of("GET", "POST"));
        c.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        c.setAllowCredentials(true);
        return request -> c;
    }
    // #endregion
    // #region mirror
    /** 누가 물어도 "당신은 괜찮아요"라고 답해요. */
    static CorsConfigurationSource everyone() {
        var c = new CorsConfiguration();
        c.setAllowedOriginPatterns(List.of("*"));        // 온 출처를 그대로 되비춰요
        c.setAllowedMethods(List.of("*"));
        c.setAllowedHeaders(List.of("*"));
        c.setAllowCredentials(true);
        return request -> c;
    }
    // #endregion
    @Bean @Order(1) SecurityFilterChain none(HttpSecurity http) throws Exception { return http.securityMatcher("/none/**").authorizeHttpRequests(a -> a.anyRequest().authenticated()).csrf(c -> c.disable()).build(); }
    @Bean @Order(2) SecurityFilterChain list(HttpSecurity http, Environment env) throws Exception { return http.securityMatcher("/list/**").cors(c -> c.configurationSource(only(env.getProperty("lab.web", "https://web.example.test")))).authorizeHttpRequests(a -> a.anyRequest().authenticated()).csrf(c -> c.disable()).build(); }
    @Bean @Order(3) SecurityFilterChain all(HttpSecurity http) throws Exception { return http.securityMatcher("/all/**").cors(c -> c.configurationSource(everyone())).authorizeHttpRequests(a -> a.anyRequest().authenticated()).csrf(c -> c.disable()).build(); }
    @Bean @Order(4) SecurityFilterChain rest(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.requestMatchers("/ran").permitAll().anyRequest().authenticated()).formLogin(Customizer.withDefaults()).build(); }

    @RequestMapping(path = {"/none/me", "/list/me", "/all/me"}, produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8") String me(Authentication who) { RAN.incrementAndGet(); return who.getName() + "의 대여 기록"; }
    @GetMapping("/ran") int ran() { return RAN.getAndSet(0); }
}
