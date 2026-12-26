package ch33;

import static kit.Kit.*;

import jakarta.servlet.http.HttpSession;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import ride.PortalDoor;
import ride.Trip;

/** 로그인한 회원이 밖의 계정을 스스로 잇고 떼요. 과제 B02~B06도 이 프로그램이에요. */
public class Linking {
    static final Duration FRESH = Duration.ofMinutes(5);
    static final String ONE = "https://one.example.test", TWO = "https://two.example.test";
    static volatile Duration later = Duration.ZERO;      // 시계를 앞으로 돌리는 칸
    static volatile boolean locking = true, binding = true;
    record Proof(String iss, String sub) { }
    /** 제공자 확인을 마친 결과. 진짜라면 ID 토큰 검증이 이 자리예요(ch32.OidcClient). */
    static final Map<String, Proof> CHECKED = new ConcurrentHashMap<>();

    @Boot @Import({PortalDoor.class, Links.class})
    static class App {
        @Bean @Order(1) SecurityFilterChain links(HttpSecurity http) throws Exception {
            return http.securityMatcher("/links/**").authorizeHttpRequests(a -> a.anyRequest().authenticated()).build();
        }
        @Bean javax.sql.DataSource dataSource() { var d = new org.h2.jdbcx.JdbcDataSource(); d.setURL("jdbc:h2:mem:links;DB_CLOSE_DELAY=-1"); return d; }
        @Bean JdbcTemplate db(javax.sql.DataSource d) {
            var db = new JdbcTemplate(d);
            for (String s : SCHEMA.split(";")) db.execute(s);
            db.update("INSERT INTO account VALUES ('u1', TRUE), ('u2', TRUE), ('u3', FALSE)"); return db;
        }
        @Bean TransactionTemplate tx(javax.sql.DataSource d) { return new TransactionTemplate(new DataSourceTransactionManager(d)); }
    }
    // #region schema
    static final String SCHEMA = """
        CREATE TABLE account (
          uid      VARCHAR(40) PRIMARY KEY,       -- 우리가 만든 번호
          password BOOLEAN NOT NULL);             -- 비밀번호로도 들어오나
        CREATE TABLE external_id (
          issuer   VARCHAR(200) NOT NULL,
          subject  VARCHAR(255) NOT NULL,
          uid      VARCHAR(40) NOT NULL REFERENCES account,
          PRIMARY KEY (issuer, subject))          -- 밖의 계정 하나는 한 회원만
        """;
    // #endregion

    @RestController
    record Links(JdbcTemplate db, TransactionTemplate tx) {
        // #region start
        @PostMapping("/links/start")
        ResponseEntity<String> start(Authentication me, HttpSession session) {
            if (!fresh(me)) return answer(403, "need_reauth");   // 방금 확인했나
            String state = Trip.random();
            session.setAttribute("linking", state);              // 이 브라우저의 일
            return answer(200, state);
        }
        // #endregion

        // #region finish
        @GetMapping("/links/callback")
        ResponseEntity<String> finish(@RequestParam String state,
                @RequestParam String code, Authentication me, HttpSession session) {
            Object mine = session.getAttribute("linking");
            session.removeAttribute("linking");                  // 한 번만
            if (binding && !state.equals(mine)) return answer(400, "not_started_here");
            Proof p = CHECKED.get(code);                         // 제공자 확인
            try {
                db.update("INSERT INTO external_id VALUES (?,?,?)",
                        p.iss(), p.sub(), me.getName());
                return answer(200, "linked");
            } catch (DuplicateKeyException already) {            // 먼저 이은 사람이 있음
                String owner = db.queryForObject("SELECT uid FROM external_id"
                        + " WHERE issuer=? AND subject=?",
                        String.class, p.iss(), p.sub());
                return owner.equals(me.getName())
                        ? answer(200, "linked") : answer(409, "conflict");
            }
        }
        // #endregion

        // #region remove
        @PostMapping("/links/remove")
        ResponseEntity<String> remove(@RequestParam String iss, Authentication me) {
            if (!fresh(me)) return answer(403, "need_reauth");
            return tx.execute(t -> {
                boolean password = db.queryForObject("SELECT password FROM account"
                        + " WHERE uid=?" + (locking ? " FOR UPDATE" : ""),
                        Boolean.class, me.getName());            // 한 줄로 세워요
                int links = db.queryForObject("SELECT COUNT(*) FROM external_id"
                        + " WHERE uid=?", Integer.class, me.getName());
                if (!password && links <= 1) return answer(409, "last_way_in");
                nap(100);                                        // 틈을 넓혀요(실험용)
                db.update("DELETE FROM external_id WHERE uid=? AND issuer=?",
                        me.getName(), iss);
                return answer(200, "removed");
            });
        }
        // #endregion
        static boolean fresh(Authentication me) {
            return me.getAuthorities().stream().filter(FactorGrantedAuthority.class::isInstance).map(FactorGrantedAuthority.class::cast)
                    .anyMatch(f -> f.getIssuedAt().plus(FRESH).isAfter(Instant.now().plus(later)));
        }
        static ResponseEntity<String> answer(int status, String word) { return ResponseEntity.status(status).body(word); }
    }

    static final int[] W = {42, 24, 12};
    static Web.Server s; static JdbcTemplate db;
    static Web.Caller in(String who) { var c = s.caller(); PortalDoor.login(c, who); return c; }
    static Web.Reply start(Web.Caller c) { return c.post("/links/start", Map.of("_csrf", PortalDoor.csrf(c))); }
    static Web.Reply link(Web.Caller c, Proof p) { var st = start(c); return st.status() != 200 ? st : finish(c, st.body(), p); }
    static Web.Reply finish(Web.Caller c, String state, Proof p) { String code = Trip.random(); CHECKED.put(code, p); return c.get("/links/callback?state=" + state + "&code=" + code); }
    static Web.Reply remove(Web.Caller c, String iss) { return c.post("/links/remove", Map.of("iss", iss, "_csrf", PortalDoor.csrf(c))); }
    static int links() { return db.queryForObject("SELECT COUNT(*) FROM external_id", Integer.class); }
    static void show(String what, Web.Reply r) { row(W, what, r.status() + " " + r.body(), links() + "건"); }
    static void clean() { db.update("DELETE FROM external_id"); }
    static void head(String title) { row(W, title, "답", "이어진 수"); }

    public static void main(String[] args) throws Exception {
        String only = args.length == 0 ? "" : args[0];
        try (var server = Web.start(App.class); var pool = Executors.newFixedThreadPool(2)) {
            s = server; db = s.get(JdbcTemplate.class); var p17 = new Proof(ONE, "17"); boolean gap = false;
            if (only.isEmpty() || only.equals("B02")) {
                head("최근 확인"); var u1 = in("u1"); later = Duration.ofMinutes(6); show("로그인하고 6분 뒤에 이으려 함", link(u1, p17)); later = Duration.ZERO;
                PortalDoor.login(u1, "u1"); show("비밀번호를 다시 확인하고", link(u1, p17)); clean(); gap = true;
            }
            if (only.isEmpty() || only.matches("B0[345]")) {
                if (gap) say(""); head("잇기"); var u1 = in("u1"); var u2 = in("u2"); show("u1이 1번 제공자의 17을", link(u1, p17));
                if (!only.matches("B0[45]")) show("u1이 같은 것을 한 번 더", link(u1, p17));
                if (!only.matches("B0[35]")) show("u2가 2번 제공자의 17을", link(u2, new Proof(TWO, "17")));
                if (!only.matches("B0[34]")) { show("u2가 1번 제공자의 17을", link(u2, p17)); row(W, "  그래도 1번 제공자의 17은", db.queryForObject("SELECT uid FROM external_id WHERE issuer=? AND subject='17'", String.class, ONE) + "의 것"); }
                clean(); gap = true;
            }
            if (only.isEmpty() || only.equals("CSRF")) {
                say(""); head("도둑이 자기 밖의 계정을 u1에게 이으려 함"); var u1 = in("u1"); var thief = in("u2"); var his = new Proof(TWO, "66"); binding = false; show("돌아온 결과만 봄", finish(u1, start(thief).body(), his)); clean(); binding = true; show("시작한 브라우저인지 봄", finish(u1, start(thief).body(), his)); clean();
            }
            if (only.isEmpty() || only.equals("B06")) {
                if (gap) say(""); head("떼기(u3은 비밀번호가 없고 밖의 계정이 둘)"); var a = in("u3"); var b = in("u3");
                for (boolean lock : new boolean[]{false, true}) {
                    locking = lock; db.update("INSERT INTO external_id VALUES (?,'31','u3'),(?,'32','u3')", ONE, TWO); var gate = new CyclicBarrier(2);
                    var x = pool.submit(() -> { gate.await(); return remove(a, ONE); }); var y = pool.submit(() -> { gate.await(); return remove(b, TWO); }); var both = new ArrayList<>(List.of(x.get().status(), y.get().status())); Collections.sort(both);
                    row(W, (lock ? "회원 줄을 잡고 셈" : "그냥 셈") + ": 둘을 동시에", both.get(0) + ", " + both.get(1), links() + "건"); if (!lock) clean();
                }
                show("남은 하나까지", remove(a, db.queryForObject("SELECT issuer FROM external_id", String.class))); clean();
            }
        }
    }
}
