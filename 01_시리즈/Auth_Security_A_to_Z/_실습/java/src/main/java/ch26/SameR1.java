package ch26;

import static kit.Kit.*;
import static ride.Ride.*;

import java.util.*;
import java.util.function.BiFunction;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import ride.Keys;
import ride.Mint;
import ride.Store;

/** A의 R1과 B의 R1. 여섯 가지 기능에 지역 조건을 넣은 판과 빠뜨린 판을 함께 켜요. */
public class SameR1 {
    @Boot @Import({Store.class, Keys.class}) @RestController static class App {
        final JdbcTemplate db; final Map<String, String> cache = new HashMap<>();
        App(JdbcTemplate db) { this.db = db; }
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).csrf(c -> c.disable()).sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).build(); }

        // #region tenant
        /** 주소의 지역은 "요청"일 뿐이에요. 소속 표에 있어야 믿어요. */
        String tenant(Jwt who, String asked) {
            return db.queryForList("""
                    SELECT tenant FROM membership
                     WHERE issuer = ? AND subject_id = ? AND tenant = ? AND active
                    """, String.class, who.getClaimAsString("iss"),
                    who.getSubject(), asked)
                    .stream().findFirst().orElseThrow(NotMine::new);
        }
        // #endregion
        @ResponseStatus(org.springframework.http.HttpStatus.NOT_FOUND) static class NotMine extends RuntimeException { }

        // 지역을 빠뜨린 판 ---------------------------------------------------
        @GetMapping("/bad/rentals/{id}") List<String> one(@PathVariable String id) { return db.queryForList("SELECT bike FROM rental WHERE rental_id = ?", String.class, id); }
        @GetMapping("/bad/rentals") List<String> list() { return db.queryForList("SELECT bike FROM rental ORDER BY bike", String.class); }
        @GetMapping("/bad/count") int count() { return db.queryForObject("SELECT COUNT(*) FROM rental", Integer.class); }
        @PostMapping("/bad/rentals/{id}/return") int write(@PathVariable String id) { return db.update("UPDATE rental SET requested = TRUE WHERE rental_id = ?", id); }
        @GetMapping("/bad/export") String export() { return String.join(",", db.queryForList("SELECT bike FROM rental ORDER BY bike", String.class)); }
        // #region cache
        @GetMapping("/bad/cached/{id}") String cachedBad(@PathVariable String id) {
            return cache.computeIfAbsent("rental:" + id, k -> bike("A", id));
        }
        @GetMapping("/t/{asked}/cached/{id}") String cached(
                @AuthenticationPrincipal Jwt who, @PathVariable String asked,
                @PathVariable String id) {
            String t = tenant(who, asked);                 // 확인이 먼저
            return cache.computeIfAbsent("rental:" + t + ":" + id,
                    k -> bike(t, id));                      // 이름표에 지역
        }
        // #endregion
        String bike(String t, String id) { return db.queryForObject("SELECT bike FROM rental WHERE tenant = ? AND rental_id = ?", String.class, t, id); }

        // 지역을 넣은 판 -----------------------------------------------------
        @GetMapping("/t/{asked}/rentals/{id}") List<String> one(@AuthenticationPrincipal Jwt who, @PathVariable String asked, @PathVariable String id) { return db.queryForList("SELECT bike FROM rental WHERE tenant = ? AND rental_id = ?", String.class, tenant(who, asked), id); }
        @GetMapping("/t/{asked}/rentals") List<String> list(@AuthenticationPrincipal Jwt who, @PathVariable String asked) { return db.queryForList("SELECT bike FROM rental WHERE tenant = ? ORDER BY bike", String.class, tenant(who, asked)); }
        @GetMapping("/t/{asked}/count") int count(@AuthenticationPrincipal Jwt who, @PathVariable String asked) { return db.queryForObject("SELECT COUNT(*) FROM rental WHERE tenant = ?", Integer.class, tenant(who, asked)); }
        @PostMapping("/t/{asked}/rentals/{id}/return") int write(@AuthenticationPrincipal Jwt who, @PathVariable String asked, @PathVariable String id) { return db.update("UPDATE rental SET requested = TRUE WHERE tenant = ? AND rental_id = ? AND owner_id = ?", tenant(who, asked), id, who.getSubject()); }
        @GetMapping("/t/{asked}/export") String export(@AuthenticationPrincipal Jwt who, @PathVariable String asked) { return String.join(",", list(who, asked)); }
        @GetMapping("/bad/header/{id}") List<String> header(@RequestHeader("X-Tenant") String t, @PathVariable String id) { return db.queryForList("SELECT bike FROM rental WHERE tenant = ? AND rental_id = ?", String.class, t, id); }
    }

    public static void main(String[] args) {
        try (var s = Web.start(App.class)) {
            var db = s.get(JdbcTemplate.class); var u3 = s.caller().with(Mint.access(s.get(JwtEncoder.class), "u3", READ, RETURN)); var u1 = s.caller().with(Mint.access(s.get(JwtEncoder.class), "u1", READ, RETURN)); int[] w = {24, 28, 26};
            row(w, "B 지역의 u3이", "지역 조건을 빠뜨림", "지역 조건을 넣음");
            row(w, "R1 하나 보기", u3.get("/bad/rentals/R1").body(), u3.get("/t/B/rentals/R1").body());
            row(w, "목록", u3.get("/bad/rentals").body(), u3.get("/t/B/rentals").body());
            row(w, "개수 세기", u3.get("/bad/count").body() + "건", u3.get("/t/B/count").body() + "건");
            int bad = Integer.parseInt(u3.post("/bad/rentals/R1/return").body()); String who = String.join(", ", db.queryForList("SELECT tenant FROM rental WHERE requested ORDER BY tenant", String.class)); Store.reset(db);
            int good = Integer.parseInt(u3.post("/t/B/rentals/R1/return").body()); String who2 = String.join(", ", db.queryForList("SELECT tenant FROM rental WHERE requested ORDER BY tenant", String.class));
            row(w, "R1 반납 요청", bad + "건 바뀜(" + who + ")", good + "건 바뀜(" + who2 + ")");
            row(w, "내보내기", u3.get("/bad/export").body(), u3.get("/t/B/export").body());
            u1.get("/bad/cached/R1"); u1.get("/t/A/cached/R1"); row(w, "u1 다음에 캐시로 보기", u3.get("/bad/cached/R1").body() + " (u1의 것)", u3.get("/t/B/cached/R1").body());
            say(""); row(new int[]{52, 10}, "u3이 지역 이름을 바꿔 A라고 하면", "답"); row(new int[]{52, 10}, "머리글 X-Tenant: A를 그대로 믿는 서버", u3.get("/bad/header/R1", "X-Tenant", "A").body()); row(new int[]{52, 10}, "소속 표와 견주는 서버(/t/A/…)", u3.get("/t/A/rentals/R1").status());
        }
    }
}
