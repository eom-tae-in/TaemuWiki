package ch22;

import static kit.Kit.*;
import static ride.Ride.*;

import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import ride.Keys;
import ride.Mint;
import ride.Store;

/** 주소의 문, 메서드의 문, 자료의 문. 같은 반납을 네 가지 길로 불러 봐요. */
public class ThreeDoors {
    // #region service
    @Service static class Returns {
        final JdbcTemplate db; Returns(JdbcTemplate db) { this.db = db; }

        /** 문이 없는 메서드. 부르는 쪽이 확인했으리라 믿어요. */
        public int plain(String id) {
            return db.update("UPDATE rental SET requested = TRUE "
                    + "WHERE tenant = 'A' AND rental_id = ?", id);
        }
        /** 메서드 앞에 문이 있어요. */
        @PreAuthorize("hasAuthority('SCOPE_rental.return')")
        public int guarded(String id) { return plain(id); }

        /** 같은 클래스의 메서드를 바로 불러요. 문을 지나지 않아요. */
        public int nightly(String id) { return this.guarded(id); }

        /** 메서드의 문과 "내 것만"이라는 자료의 문이 함께 있어요. */
        @PreAuthorize("hasAuthority('SCOPE_rental.return')")
        public int mine(String id) {
            String me = SecurityContextHolder.getContext()
                    .getAuthentication().getName();
            return db.update("UPDATE rental SET requested = TRUE "
                    + "WHERE tenant = 'A' AND rental_id = ? AND owner_id = ?",
                    id, me);
        }
    }
    // #endregion
    @Boot @Import({Store.class, Keys.class, Returns.class}) @RestController static class App {
        final Returns returns; App(Returns r) { returns = r; }
        // #region url
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
            return http.authorizeHttpRequests(a -> a
                            .requestMatchers(HttpMethod.POST, "/plain/*")
                                .hasAuthority("SCOPE_rental.return")
                            .anyRequest().authenticated())
                    // #endregion
                    .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).csrf(c -> c.disable()).sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).build();
        }
        @PostMapping("/plain/{id}") int plain(@PathVariable String id) { return returns.plain(id); }
        @PostMapping("/v2/plain/{id}") int renamed(@PathVariable String id) { return returns.plain(id); }         // 나중에 더한 주소
        @PostMapping("/guarded/{id}") int guarded(@PathVariable String id) { return returns.guarded(id); }
        @PostMapping("/nightly/{id}") int nightly(@PathVariable String id) { return returns.nightly(id); }
        @PostMapping("/mine/{id}") int mine(@PathVariable String id) { return returns.mine(id); }
    }

    public static void main(String[] args) {
        try (var s = Web.start(App.class)) {
            var db = s.get(JdbcTemplate.class); var key = s.get(JwtEncoder.class); var returns = s.get(Returns.class); int[] w = {40, 22, 12};
            var weak = s.caller().with(Mint.access(key, "u1", READ)); var full = s.caller().with(Mint.access(key, "u1", READ, RETURN));
            row(w, "반납 범위가 없는 u1", "답", "바뀐 대여");
            http(w, db, "주소의 문", weak, "/plain/R1"); http(w, db, "나중에 더한 주소(/v2/…)", weak, "/v2/plain/R1"); http(w, db, "메서드의 문", weak, "/guarded/R1"); http(w, db, "같은 클래스에서 부름", weak, "/nightly/R1");
            say(""); row(w, "HTTP 없이 바로 부름(예약 작업, 시험)", "답", "바뀐 대여"); direct(w, db, "문이 없는 메서드", () -> returns.plain("R1")); direct(w, db, "메서드의 문", () -> returns.guarded("R1")); direct(w, db, "new로 직접 만든 객체", () -> new Returns(db).guarded("R1"));
            say(""); row(w, "반납 범위가 있는 u1이 u2의 R2를", "답", "바뀐 대여"); http(w, db, "주소의 문", full, "/plain/R2"); http(w, db, "메서드의 문", full, "/guarded/R2"); http(w, db, "메서드의 문 + 자료의 문", full, "/mine/R2"); http(w, db, "그 길로 자기 R1을", full, "/mine/R1");
        }
    }
    static void http(int[] w, JdbcTemplate db, String what, Web.Caller c, String path) { Store.reset(db); int st = c.post(path).status(); row(w, what, st, Store.requested(db) + "건"); }
    static void direct(int[] w, JdbcTemplate db, String what, java.util.concurrent.Callable<Integer> work) {
        Store.reset(db); String r; try { work.call(); r = "됨"; } catch (AccessDeniedException e) { r = "거절"; } catch (Exception e) { r = e.getClass().getSimpleName().startsWith("AuthenticationCredentials") ? "거절(누구인지 없음)" : e.toString(); } row(w, what, r, Store.requested(db) + "건");
    }
}
