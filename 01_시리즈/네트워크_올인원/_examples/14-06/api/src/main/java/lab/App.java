package lab;

import java.time.Duration;
import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@SpringBootApplication
@RestController
public class App {
    /** OPEN=off로 켜면 CORS를 빼먹은 서버가 돼요 */
    @Bean
    SecurityFilterChain chain(HttpSecurity http) throws Exception {
        if (!"off".equals(System.getenv("OPEN"))) http.cors(Customizer.withDefaults());
        else http.cors(c -> c.disable());
        return http.csrf(c -> c.disable())                                   // 이 실습만 꺼요. 14-07에서 켜요
            .authorizeHttpRequests(a -> a.requestMatchers("/open/**").permitAll().anyRequest().authenticated())
            .httpBasic(Customizer.withDefaults()).build();
    }

    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource() {
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of("https://www.example.com"));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        cors.setAllowedHeaders(List.of("Content-Type", "Authorization"));
        cors.setExposedHeaders(List.of("X-Total-Count"));
        cors.setAllowCredentials(true);
        cors.setMaxAge(Duration.ofHours(1));
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }

    @RequestMapping("/open/bikes")
    ResponseEntity<String> bikes(HttpServletRequest request) {
        return ResponseEntity.ok().header("X-Total-Count", "3").header("X-Trace", "t1").body(request.getMethod() + " 처리함");
    }

    @GetMapping("/mine")
    String mine() { return "내 정보"; }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}
