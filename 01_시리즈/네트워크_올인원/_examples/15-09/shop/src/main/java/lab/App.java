package lab;

import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 로그인과 장바구니. 같은 앱을 두 대 켜고, 세션을 메모리나 Redis에 둬요. */
@SpringBootApplication
@RestController
public class App {
    static final String NAME = System.getenv().getOrDefault("NAME", "?");

    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @Bean UserDetailsService users() { return new InMemoryUserDetailsManager(User.withUsername("mina").password("{noop}mina-pw").roles("GUEST").build()); }

    @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(a -> a.requestMatchers("/up").permitAll().anyRequest().authenticated())
            .formLogin(f -> f.successHandler((q, s, who) -> s.setStatus(204)).failureHandler((q, s, e) -> s.setStatus(401)))
            .logout(l -> l.logoutSuccessHandler((q, s, who) -> s.setStatus(204)))
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .requestCache(c -> c.disable())
            .csrf(c -> c.disable())                 // curl로 보는 실습이라 꺼요. 실제 화면에서는 켜요
            .build();
    }

    @GetMapping("/up") String up() { return NAME; }
    @GetMapping("/me") String me(Authentication who) { return who.getName() + " (" + NAME + ")"; }

    /** 세션에 담긴 목록을 꺼내 하나를 더해 다시 넣어요. 동시에 부르면 서로 덮어써요. */
    @SuppressWarnings("unchecked")
    @PostMapping("/cart") int add(@RequestParam String item, HttpSession s) throws InterruptedException {
        List<String> cart = new ArrayList<>((List<String>) (s.getAttribute("cart") instanceof List<?> l ? l : List.of()));
        cart.add(item); Thread.sleep(20); s.setAttribute("cart", cart); return cart.size();
    }
    @GetMapping("/cart") Map<String, Object> cart(HttpSession s) { return Map.of("count", s.getAttribute("cart") instanceof List<?> l ? l.size() : 0, "server", NAME); }
}
