package ch11;

import static kit.Kit.*;
import static ride.Ride.*;

import kit.Boot;
import kit.Nginx;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ride.Keys;
import ride.Mint;

/** u1의 답이 앞단 캐시에 남으면 u2는 무엇을 받나요? 앞단은 진짜 nginx예요. */
public class SharedCache {
    @Boot @Import({Keys.class, Api.class})
    static class App {
        // #region bare
        /** 스프링이 붙여 주는 캐시 머리글을 끈 문. */
        @Bean @Order(1) SecurityFilterChain bare(HttpSecurity http) throws Exception {
            return http.securityMatcher("/bare/**")
                    .headers(h -> h.cacheControl(c -> c.disable()))
                    .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                    .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build();
        }
        // #endregion
        @Bean @Order(2) SecurityFilterChain usual(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build(); }
    }
    @RestController static class Api {
        static String mine(Jwt who) { return who.getSubject() + "의 대여"; }
        @GetMapping("/bare/none") String none(@AuthenticationPrincipal Jwt who) { return mine(who); }
        @GetMapping("/bare/public") ResponseEntity<String> open(@AuthenticationPrincipal Jwt who) { return with("public, max-age=60", who); }
        @GetMapping("/bare/private") ResponseEntity<String> own(@AuthenticationPrincipal Jwt who) { return with("private, max-age=60", who); }
        @GetMapping("/usual") String usual(@AuthenticationPrincipal Jwt who) { return mine(who); }
        static ResponseEntity<String> with(String how, Jwt who) { return ResponseEntity.ok().header("Cache-Control", how).body(mine(who)); }
    }

    // #region nginx
    static final String NGINX = """
            proxy_cache_path /tmp/c keys_zone=shared:1m;
            server {
                listen PORT;
                location / {
                    proxy_pass http://127.0.0.1:APP;
                    proxy_cache shared;
                    proxy_cache_valid 200 1m;    # 머리글이 없으면 1분 보관
                }
            }
            """;
    // #endregion

    public static void main(String[] args) {
        try (var app = Web.start(App.class); var front = new Nginx(NGINX.replace("APP", "" + app.port()))) {
            var key = app.get(JwtEncoder.class); int[] w = {30, 48};
            row(w, "API가 붙인 Cache-Control", "앞단을 거쳐 u2가 받은 답");
            for (String[] c : new String[][]{{"없음", "/bare/none"}, {"public, max-age=60", "/bare/public"}, {"private, max-age=60", "/bare/private"}, {"스프링의 처음 값", "/usual"}}) {
                front.caller().with(Mint.access(key, "u1", READ)).get(c[1]); var r = front.caller().with(Mint.access(key, "u2", READ)).get(c[1]);
                row(w, c[0], r.body() + (r.body().startsWith("u1") ? "  ← 남의 것" : ""));
            }
            say(""); say("토큰 없이 불러도: %s", front.caller().get("/bare/public").status() + " " + front.caller().get("/bare/public").body());
            say("스프링의 처음 값: %s", app.caller().with(Mint.access(key, "u1", READ)).get("/usual").header("Cache-Control"));
        }
    }
}
