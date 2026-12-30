package lab;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 토큰만 보고 답하는 API. 세션도, 사용자 표도 없어요. */
@SpringBootApplication
@RestController
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @Bean SecurityFilterChain chain(HttpSecurity http, @Value("${ask-every-time:false}") boolean ask) throws Exception {
        return http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/sales").hasAnyAuthority("ROLE_BOSS", "SCOPE_sales.read")
                .requestMatchers("/bikes").hasAuthority("SCOPE_bikes.read")      // 15-06에서 써요
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> {     // ask-every-time이면 요청마다 토큰 서버에 물어요 (15-05)
                if (ask) o.opaqueToken(Customizer.withDefaults()); else o.jwt(Customizer.withDefaults());
            })
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(c -> c.disable())          // 쿠키를 안 쓰는 API라 꺼요
            .build();
    }

    @GetMapping("/me") Map<String, Object> me(Authentication who) {
        List<String> roles = who.getAuthorities().stream().map(GrantedAuthority::getAuthority)
            .filter(r -> r.startsWith("ROLE_")).toList();
        return Map.of("name", who.getName(), "roles", roles, "server", System.getenv().getOrDefault("NAME", "?"));
    }

    @GetMapping("/bikes") List<Map<String, Object>> bikes(Authentication who) {
        return List.of(Map.of("id", 123, "name", "빨간 자전거", "owner", who.getName()));
    }

    @GetMapping("/sales") Map<String, Object> sales() { return Map.of("today", 1_240_000, "at", Instant.now().toString()); }
}
