package ch11;

import java.net.URI;
import java.util.Map;
import kit.Boot;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 로그인 뒤에 돌아갈 곳을 주소에서 받아요. browser/11-leaves가 진짜 브라우저로 불러요. */
@Boot @RestController
public class Redirects {
    @Bean SecurityFilterChain open(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }

    // #region wrong
    /** 우리 주소는 '/'로 시작하니까, '/'로 시작하면 괜찮다고 봤어요. */
    @GetMapping("/wrong/done")
    ResponseEntity<Void> wrong(String next) {
        return go(next.startsWith("/") ? next : "/portal");
    }
    // #endregion

    // #region right
    /** 갈 수 있는 곳에 이름을 붙이고, 이름만 받아요. */
    static final Map<String, String> PLACES = Map.of(
            "portal", "/portal", "rentals", "/my/rentals");

    @GetMapping("/right/done")
    ResponseEntity<Void> right(String next) {
        return go(PLACES.getOrDefault(next, "/portal"));
    }
    // #endregion

    static ResponseEntity<Void> go(String where) { return ResponseEntity.status(302).header("Location", where).build(); }
    @GetMapping({"/portal", "/my/rentals", "/{any}"}) String page() { return "ok"; }
}
