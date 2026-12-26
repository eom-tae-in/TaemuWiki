package ch00;

import static kit.Kit.*;
import static ride.Ride.*;

import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import ride.Keys;
import ride.Mint;
import ride.Store;

/** 일부러 깬 판: 로그인했는지만 봐요. */
public class OnlyLoggedIn {
    @Boot @Import({Store.class, Keys.class, Naive.class})
    static class App {
        // #region door
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
            return http.csrf(c -> c.disable())
                    .authorizeHttpRequests(a -> a.anyRequest().authenticated())   // 로그인했으면 통과
                    .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build();
        }
        // #endregion
    }

    @RestController
    static class Naive {
        final JdbcTemplate db;
        Naive(JdbcTemplate db) { this.db = db; }
        // #region naive
        @PostMapping("/api/tenants/{tenant}/rentals/{id}/return-requests")
        ResponseEntity<Void> request(@PathVariable String id) {
            int rows = db.update("""
                    UPDATE rental SET requested = TRUE WHERE rental_id = ?
                    """, id);
            return ResponseEntity.status(rows > 0 ? 204 : 404).build();
        }
        // #endregion
    }

    public static void main(String[] args) {
        int[] w = {30, 6, 8};
        try (var server = Web.start(App.class)) {
            var key = server.get(JwtEncoder.class); var db = server.get(JdbcTemplate.class); var app = server.caller();
            row(w, "한 일", "답", "바뀐 행", "바뀐 대여");
            for (String[] c : new String[][]{{"조회 범위만 있는 u1이 A의 R1", "u1", READ, "A/rentals/R1"}, {"u1이 u2의 대여 A의 R2", "u1", RETURN, "A/rentals/R2"}, {"관리자 m1이 A의 R1", "m1", RETURN, "A/rentals/R1"}}) {
                Store.reset(db);
                var r = app.send("POST", "/api/tenants/" + c[3] + "/return-requests", null, "Authorization", Mint.bearer(key, c[1], c[2]));
                row(w, c[0], r.status(), Store.requested(db) + "건", String.join(", ", db.queryForList("SELECT tenant || '의 ' || bike FROM rental WHERE requested ORDER BY tenant", String.class)));
            }
        }
    }
}
