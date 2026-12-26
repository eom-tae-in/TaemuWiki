package ch03;

import static kit.Kit.*;
import static ride.Ride.*;

import java.util.Map;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import ride.Keys;
import ride.Mint;
import ride.Store;

/** 일부러 깬 판: 토큰은 검증했는데, 누구인지는 본문에 적힌 대로 믿어요. */
public class BodySaysSo {
    @Boot @Import({Store.class, Keys.class, Api.class})
    static class App {
        @org.springframework.context.annotation.Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
            return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().hasAuthority("SCOPE_rental.return")).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build();
        }
    }

    @RestController
    static class Api {
        final JdbcTemplate db;
        Api(JdbcTemplate db) { this.db = db; }
        static final String SQL = "UPDATE rental SET requested = TRUE WHERE tenant = ? AND rental_id = ? AND owner_id = ?";

        // #region wrong
        @PostMapping("/wrong/returns")
        ResponseEntity<Void> wrong(@RequestBody Map<String, String> body) {
            String who = body.get("userId");                 // 앱이 적어 준 이름
            return answer(db.update(SQL, body.get("tenant"), body.get("rental"), who));
        }
        // #endregion
        // #region right
        @PostMapping("/right/returns")
        ResponseEntity<Void> right(@RequestBody Map<String, String> body,
                                   @AuthenticationPrincipal Jwt token) {
            String who = token.getSubject();                 // 검증이 끝난 이름
            return answer(db.update(SQL, body.get("tenant"), body.get("rental"), who));
        }
        // #endregion
        ResponseEntity<Void> answer(int rows) { return rows == 1 ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build(); }
    }

    public static void main(String[] args) {
        try (var server = Web.start(App.class)) {
            String u1 = Mint.bearer(server.get(JwtEncoder.class), "u1", RETURN); var db = server.get(JdbcTemplate.class); var app = server.caller();
            String body = "{\"tenant\":\"A\",\"rental\":\"R2\",\"userId\":\"u2\"}";
            say("토큰의 주인 u1, 본문 %s", body);
            for (String path : new String[]{"/wrong/returns", "/right/returns"}) {
                Store.reset(db); var r = app.json("POST", path, body, "Authorization", u1);
                row(new int[]{18, 6}, path, r.status(), "u2의 B28에 적힌 반납 요청 " + Store.requested(db) + "건");
            }
        }
    }
}
