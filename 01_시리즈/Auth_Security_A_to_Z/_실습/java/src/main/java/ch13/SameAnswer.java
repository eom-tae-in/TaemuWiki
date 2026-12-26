package ch13;

import static kit.Kit.*;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 가입한 사람인지 아닌지가 답이나 걸린 시간으로 드러나나요? */
public class SameAnswer {
    static final String PASSWORD = UUID.randomUUID().toString();
    static final Map<String, String> KEPT = Map.of("u1", new BCryptPasswordEncoder(10).encode(PASSWORD));

    @Boot @RestController static class App {
        static final PasswordEncoder ENCODER = new BCryptPasswordEncoder(10);
        // #region wrong
        @PostMapping("/naive/login")
        ResponseEntity<String> naive(String username, String password) {
            String kept = KEPT.get(username);
            if (kept == null)                                 // 해시를 계산하지 않고 바로 답해요
                return ResponseEntity.status(401).body("없는 아이디예요");
            if (!ENCODER.matches(password, kept))
                return ResponseEntity.status(401).body("비밀번호가 틀렸어요");
            return ResponseEntity.ok("환영해요");
        }
        // #endregion
        @Bean PasswordEncoder passwords() { return ENCODER; }
        @Bean UserDetailsService people() { return new InMemoryUserDetailsManager(User.withUsername("u1").password(KEPT.get("u1")).build()); }
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.requestMatchers("/naive/login").permitAll().anyRequest().authenticated()).formLogin(Customizer.withDefaults()).build(); }
    }

    public static void main(String[] args) {
        try (var server = Web.start(App.class)) {
            int[] w = {20, 10, 26, 12};
            row(w, "로그인", "아이디", "답", "걸린 시간");
            for (String path : new String[]{"/naive/login", "/login"}) for (String who : new String[]{"u1", "nobody"}) {
                long[] t = new long[15]; Web.Reply r = null;
                for (int i = 0; i < 17; i++) { var c = server.caller(); long s = System.nanoTime(); r = c.post(path, Map.of("username", who, "password", "wrong")); if (i > 1) t[i - 2] = System.nanoTime() - s; }
                Arrays.sort(t); row(w, path.equals("/login") ? "스프링의 로그인" : "직접 만든 로그인", who.equals("u1") ? "있음" : "없음", r.body().isEmpty() ? r.status() + " " + r.header("Location").replaceFirst("^http://[^/]+", "") : r.status() + " " + r.body(), Math.round(t[7] / 1e6) + "ms");
            }
        }
    }
}
