package ch06;

import static kit.Kit.*;
import static ride.Ride.*;

import java.time.Duration;
import java.time.Instant;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import ride.Keys;
import ride.Mint;

/** 새로 받은 토큰은 새로 확인한 사람일까요? */
public class FreshToken {
    static final Duration LIMIT = Duration.ofMinutes(5);

    @Boot @Import({Keys.class, Api.class})
    static class App {
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build(); }
    }
    @RestController static class Api {
        // #region wrong
        @PostMapping("/wrong/link")
        ResponseEntity<Void> byIssuedAt(@AuthenticationPrincipal Jwt token) {
            return answer(token.getIssuedAt());              // 토큰을 만든 시각
        }
        // #endregion
        // #region right
        @PostMapping("/right/link")
        ResponseEntity<Void> byAuthTime(@AuthenticationPrincipal Jwt token) {
            return answer(token.getClaimAsInstant("auth_time"));   // 사람을 확인한 시각
        }

        ResponseEntity<Void> answer(Instant when) {
            boolean fresh = when != null && when.isAfter(Instant.now().minus(LIMIT));
            if (fresh) return ResponseEntity.noContent().build();
            return ResponseEntity.status(401).header("WWW-Authenticate", """
                    Bearer error="insufficient_user_authentication", max_age=300\
                    """).build();
        }
        // #endregion
    }

    public static void main(String[] args) {
        try (var server = Web.start(App.class)) {
            var key = server.get(JwtEncoder.class); var now = Instant.now();
            int[] w = {34, 14, 14};
            row(w, "토큰", "/wrong/link", "/right/link");
            show(w, server, "방금 로그인", token(key, now, now));
            show(w, server, "2시간 전 로그인, 방금 갱신", token(key, now, now.minusSeconds(7200)));
            show(w, server, "로그인 시각을 안 적은 토큰", token(key, now, null));
            say("");
            say("거절할 때 붙인 WWW-Authenticate:"); say("  %s", server.caller().with(token(key, now, null)).post("/right/link").header("WWW-Authenticate"));
        }
    }
    static String token(JwtEncoder key, Instant issued, Instant auth) { return Mint.token(key, s -> s.more = c -> { c.issuedAt(issued); if (auth != null) c.claim("auth_time", auth.getEpochSecond()); }); }
    static void show(int[] w, Web.Server s, String what, String token) { var c = s.caller().with(token); row(w, what, c.post("/wrong/link").status(), c.post("/right/link").status()); }
}
