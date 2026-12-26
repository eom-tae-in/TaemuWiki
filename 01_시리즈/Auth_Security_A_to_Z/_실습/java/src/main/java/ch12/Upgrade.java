package ch12;

import static kit.Kit.*;

import java.util.Map;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 옛 저장값을 새 방식으로 옮겨요. 서버는 비밀번호를 모르니, 로그인한 순간에만 옮길 수 있어요. */
public class Upgrade {
    static final Map<String, String> PASSWORDS = Map.of("u1", java.util.UUID.randomUUID().toString(), "u2", java.util.UUID.randomUUID().toString());

    // #region members
    /** 회원 표에서 읽고, 바꿔 저장하라는 부름도 받아요. */
    record Members(JdbcTemplate db)
            implements UserDetailsService, UserDetailsPasswordService {
        @Override public UserDetails loadUserByUsername(String name) {
            return db.query("SELECT kept FROM login WHERE member = ?",
                            (r, i) -> r.getString(1), name).stream().findFirst()
                    .map(kept -> User.withUsername(name).password(kept).build())
                    .orElseThrow(() -> new UsernameNotFoundException("없는 회원"));
        }

        /** 로그인이 맞았고 저장 방식이 옛것이면 스프링이 불러 줘요. */
        @Override public UserDetails updatePassword(UserDetails who, String kept) {
            db.update("UPDATE login SET kept = ? WHERE member = ?",
                    kept, who.getUsername());
            return User.withUserDetails(who).password(kept).build();
        }
    }
    // #endregion

    @Boot @RestController static class App {
        @Bean PasswordEncoder passwords() { return PasswordEncoderFactories.createDelegatingPasswordEncoder(); }
        @Bean JdbcTemplate db() { return new JdbcTemplate(new org.springframework.jdbc.datasource.DriverManagerDataSource("jdbc:h2:mem:upgrade;DB_CLOSE_DELAY=-1")); }
        @Bean Members members(JdbcTemplate db) { return new Members(db); }
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.requestMatchers("/csrf").permitAll().anyRequest().authenticated()).formLogin(Customizer.withDefaults()).build(); }
        @GetMapping("/csrf") String csrf(CsrfToken t) { return t.getToken(); }
    }

    public static void main(String[] args) {
        try (var server = Web.start(App.class)) {
            var db = server.get(JdbcTemplate.class); db.execute("CREATE TABLE login (member VARCHAR(8) PRIMARY KEY, kept VARCHAR(200))");
            @SuppressWarnings("deprecation") var old = new org.springframework.security.crypto.password.MessageDigestPasswordEncoder("SHA-256");
            PASSWORDS.forEach((who, p) -> db.update("INSERT INTO login VALUES (?,?)", who, "{SHA-256}" + old.encode(p)));
            int[] w = {34, 16, 16, 10}; row(w, "한 일", "u1의 방식", "u2의 방식", "답");
            show(w, db, "옮기기 전", "");
            show(w, db, "u1이 틀린 비밀번호로 로그인", login(server, "u1", "틀린 값"));
            show(w, db, "u1이 맞는 비밀번호로 로그인", login(server, "u1", PASSWORDS.get("u1")));
            show(w, db, "u1이 한 번 더 로그인", login(server, "u1", PASSWORDS.get("u1")));
            say(""); say("아직 옛 방식인 회원: %d명 (로그인하지 않으면 그대로예요)", db.queryForObject("SELECT COUNT(*) FROM login WHERE kept NOT LIKE '{bcrypt}%'", Integer.class));
        }
    }
    static String login(Web.Server s, String who, String password) {
        var c = s.caller(); var r = c.post("/login", Map.of("username", who, "password", password, "_csrf", c.get("/csrf").body())); return r.goesTo().equals("/login") ? "거절" : "성공";
    }
    static void show(int[] w, JdbcTemplate db, String what, String answer) {
        var kind = db.queryForList("SELECT SUBSTRING(kept, 1, LOCATE('}', kept)) FROM login ORDER BY member", String.class); row(w, what, kind.get(0), kind.get(1), answer);
    }
}
