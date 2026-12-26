package ch65;

import static kit.Kit.*;
import static ride.Ride.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.HttpClient;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;
import kit.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.event.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ride.*;

/** 거절한 요청이 뒤에 남긴 것을 세요. 자물쇠는 이 컴퓨터의 가짜 서버예요. */
public class SideEffects {
    static final com.nimbusds.jose.jwk.RSAKey key = Keys.newKey(); static JwtEncoder PEN;
    static final List<String> LOCK = new CopyOnWriteArrayList<>(); static int lockPort;
    static final Map<String, String> CACHE = new ConcurrentHashMap<>();
    static final HttpClient HTTP = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
    /** 진짜 HTTP로 바깥(자물쇠, 알림)에 보내요. 받은 쪽이 적은 것을 세요. */
    static void send(String path) { try { HTTP.send(java.net.http.HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + lockPort + path)).build(), java.net.http.HttpResponse.BodyHandlers.discarding()); } catch (Exception e) { throw new IllegalStateException(e); } }

    @Boot @EnableTransactionManagement @Import({ErrorDoor.class, Doors.class, AfterCommit.class}) static class App {
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build(); }
        @Bean JwtDecoder decoder() throws Exception { var d = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).validateType(false).build(); d.setJwtValidator(JwtValidators.createAtJwtValidator().issuer(ISSUER).audience(API).clientId(CLIENT).build()); return d; }
        @Bean javax.sql.DataSource source() { return new org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder().generateUniqueName(true).setType(org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType.H2).build(); }
        @Bean org.springframework.transaction.PlatformTransactionManager tx(javax.sql.DataSource s) { return new org.springframework.jdbc.datasource.DataSourceTransactionManager(s); }
        @Bean JdbcTemplate db(javax.sql.DataSource s) {
            var db = new JdbcTemplate(s);
            for (String q : """
                    CREATE TABLE rental (id VARCHAR(4) PRIMARY KEY, owner VARCHAR(4), requested BOOLEAN);
                    CREATE TABLE member (id VARCHAR(4) PRIMARY KEY, active BOOLEAN, seen INT, points INT);
                    CREATE TABLE outbox (no INT AUTO_INCREMENT PRIMARY KEY, what VARCHAR(40), sent BOOLEAN DEFAULT FALSE);
                    CREATE TABLE audit (no INT AUTO_INCREMENT PRIMARY KEY, line VARCHAR(80));
                    INSERT INTO member VALUES ('u1',TRUE,0,0),('u2',TRUE,0,0),('u8',FALSE,0,0);
                    INSERT INTO rental VALUES ('R1','u1',FALSE),('R8','u8',FALSE)""".split(";")) db.execute(q);
            return db;
        }
    }

    record Returned(String rental) { }
    @RestController static class Doors {
        final JdbcTemplate db; final TransactionTemplate tx; final ApplicationEventPublisher events;
        Doors(JdbcTemplate db, org.springframework.transaction.PlatformTransactionManager m, ApplicationEventPublisher e) { this.db = db; tx = new TransactionTemplate(m); events = e; }
        String owner(String id) { return db.queryForList("SELECT owner FROM rental WHERE id = ?", String.class, id).stream().findFirst().orElse(null); }

        // #region careless
        @PostMapping("/careless/{id}/return")
        void careless(@PathVariable String id, @AuthenticationPrincipal Jwt who) {
            CACHE.put(id, "R:" + owner(id));                    // 다음에 빨리 읽게
            db.update("INSERT INTO outbox (what) VALUES (?)", "반납 알림 " + id);
            send("/lock/" + id);                               // 잠겼는지 물어봄
            db.update("UPDATE member SET points = points + 10 WHERE id = ?",
                    who.getSubject());
            if (!mayReturn(id, who)) throw notFound();         // 검사는 맨 끝에
            db.update("UPDATE rental SET requested = TRUE WHERE id = ?", id);
        }
        // #endregion
        // #region careful
        @PostMapping("/careful/{id}/return")
        void careful(@PathVariable String id, @AuthenticationPrincipal Jwt who) {
            if (!mayReturn(id, who)) {
                db.update("INSERT INTO audit (line) VALUES (?)",
                        who.getSubject() + " RETURN " + id + " NOT_VISIBLE");
                throw notFound();
            }
            tx.executeWithoutResult(t -> {
                db.update("UPDATE rental SET requested = TRUE WHERE id = ?", id);
                db.update("INSERT INTO outbox (what) VALUES (?)", "반납 알림 " + id);
                events.publishEvent(new Returned(id));         // 확정된 뒤에 자물쇠로
            });
        }
        // #endregion
        boolean mayReturn(String id, Jwt who) { return db.queryForObject("SELECT COUNT(*) FROM rental r JOIN member m ON m.id = r.owner WHERE r.id = ? AND r.owner = ? AND m.active", Integer.class, id, who.getSubject()) == 1; }
        static ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND); }
    }
    // #region after
    @Component
    static class AfterCommit {
        @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
        void ask(Returned r) { send("/lock/" + r.rental()); }
    }
    // #endregion

    // #region snapshot
    /** 바뀔 수 있는 곳을 모두 찍어요. 표는 줄 전체를, 밖은 받은 횟수를 봐요. */
    static Map<String, Object> snapshot(JdbcTemplate db) {
        var out = new LinkedHashMap<String, Object>();
        for (String t : List.of("rental", "member", "outbox", "audit"))
            out.put(t, db.queryForList("SELECT * FROM " + t + " ORDER BY 1"));
        out.put("cache", Map.copyOf(CACHE));
        out.put("lock", LOCK.size());
        return out;
    }
    static List<String> changed(Map<String, Object> before,
                                Map<String, Object> after) {
        return before.keySet().stream()
                .filter(k -> !before.get(k).equals(after.get(k))).toList();
    }
    // #endregion
    static final Map<String, String> NAMES = Map.of("rental", "대여", "member", "포인트", "outbox", "보낼 알림", "audit", "감사", "cache", "캐시", "lock", "자물쇠");
    static String names(List<String> l) { return l.isEmpty() ? "없음" : l.stream().map(NAMES::get).collect(Collectors.joining(" ")); }

    // #region worker
    /** 보낼 알림을 뒤에서 처리하는 작업자. 답이 나간 다음에 움직여요. */
    static int worker(JdbcTemplate db) {
        var todo = db.queryForList(
                "SELECT no FROM outbox WHERE NOT sent", Integer.class);
        for (int no : todo) {
            send("/push/" + no);
            db.update("UPDATE outbox SET sent = TRUE WHERE no = ?", no);
        }
        return todo.size();
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        PEN = new Keys().encoder(new com.nimbusds.jose.jwk.source.ImmutableJWKSet<>(new com.nimbusds.jose.jwk.JWKSet(key)));
        var fake = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); lockPort = fake.getAddress().getPort(); fake.createContext("/", x -> { LOCK.add(x.getRequestURI().getPath()); x.sendResponseHeaders(204, -1); x.close(); }); fake.start();
        try (var s = Web.start(App.class)) {
            var db = s.get(JdbcTemplate.class); var u1 = s.caller().with(Mint.access(PEN, "u1", RETURN)); var u2 = s.caller().with(Mint.access(PEN, "u2", RETURN)); var u8 = s.caller().with(Mint.access(PEN, "u8", RETURN));
            int[] w = {26, 6, 40}; Object[][] tries = {{"남의 대여를 반납", u2, "R1"}, {"소속이 끝난 뒤 반납", u8, "R8"}, {"없는 대여를 반납", u2, "R9"}, {"토큰 없이 반납", s.caller(), "R1"}};
            for (String way : new String[]{"careless", "careful"}) {
                row(w, way.equals("careless") ? "검사를 끝에" : "검사를 먼저", "답", "뒤에서 바뀐 것");
                for (var t : tries) { CACHE.clear(); var before = snapshot(db); int st = ((Web.Caller) t[1]).post("/" + way + "/" + t[2] + "/return").status(); row(w, t[0], st, names(changed(before, snapshot(db)))); }
                say("");
            }
            db.update("DELETE FROM outbox"); CACHE.clear();
            int[] v = {38, 16, 20}; row(v, "u2가 u1의 대여를 반납 (검사를 끝에)", "알림을 받은 쪽", "보낼 알림"); LOCK.clear();
            u2.post("/careless/R1/return"); row(v, "답 404를 받은 바로 뒤", LOCK.stream().filter(p -> p.startsWith("/push")).count() + "건", db.queryForObject("SELECT COUNT(*) FROM outbox WHERE NOT sent", Integer.class) + "건 기다림");
            worker(db); row(v, "작업자가 한 바퀴 돈 뒤", LOCK.stream().filter(p -> p.startsWith("/push")).count() + "건", "모두 보냄"); say("");

            // #region rollback
            var tx = s.get(Doors.class).tx; var doors = s.get(Doors.class);
            Jwt me = s.get(JwtDecoder.class).decode(Mint.access(PEN, "u1", RETURN));
            LOCK.clear();
            tx.executeWithoutResult(t -> {              // 시험이 흔히 하는 모양
                doors.careful("R1", me);
                t.setRollbackOnly();                    // 끝나면 되돌림
            });
            int whenRolledBack = LOCK.size();
            // #endregion
            int[] x = {38, 14, 10}; row(x, "u1이 자기 대여를 반납", "자물쇠의 기록", "대여 표"); row(x, "끝에 되돌리는 시험", whenRolledBack + "건", db.queryForObject("SELECT requested FROM rental WHERE id='R1'", Boolean.class) ? "바뀜" : "그대로");
            LOCK.clear(); u1.post("/careful/R1/return"); row(x, "진짜로 확정하는 시험", LOCK.size() + "건", db.queryForObject("SELECT requested FROM rental WHERE id='R1'", Boolean.class) ? "바뀜" : "그대로");
        }
        fake.stop(0); System.exit(0);
    }
}
