package ch55;

import static kit.Kit.*;
import static ride.Ride.*;

import com.nimbusds.jose.jwk.RSAKey;
import java.security.Principal;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import javax.net.ssl.SSLContext;
import kit.*;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import ride.*;

/** 가짜 자물쇠에 명령을 보내요. 사람의 근거, 장치의 근거, 명령의 근거를 따로 확인해요. 진짜 자물쇠는 쓰지 않아요. */
public class MockLock {
    static RSAKey portal, commands;                 // 사람 토큰의 키, 명령에 서명하는 키

    @Boot @Import(ErrorDoor.class) static class Server {
        // #region doors
        /** 사람의 문: 액세스 토큰. */
        @Bean @Order(1) SecurityFilterChain people(HttpSecurity http)
                throws Exception {
            return http.securityMatcher("/api/**").csrf(c -> c.disable())
                    .authorizeHttpRequests(a -> a
                            .anyRequest().hasAuthority("SCOPE_rental.return"))
                    .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
                    .build();
        }
        /** 장치의 문: 등록부에 살아 있는 장치의 인증서. */
        @Bean @Order(2) SecurityFilterChain devices(HttpSecurity http,
                JdbcTemplate db) throws Exception {
            return http.securityMatcher("/devices/**").csrf(c -> c.disable())
                    .x509(x -> x.userDetailsService(name -> {
                        if (db.queryForList("SELECT 1 FROM device WHERE id = ?"
                                + " AND state = 'ACTIVE'", name).isEmpty())
                            throw new UsernameNotFoundException("등록 안 됨");
                        return User.withUsername(name).password("")
                                .authorities("DEVICE").build();
                    }))
                    .authorizeHttpRequests(a -> a
                            .anyRequest().hasAuthority("DEVICE"))
                    .build();
        }
        // #endregion
        @Bean JwtDecoder decoder() throws Exception {
            var d = NimbusJwtDecoder.withPublicKey(portal.toRSAPublicKey()).validateType(false).build();
            d.setJwtValidator(JwtValidators.createAtJwtValidator().issuer(ISSUER).audience(API).clientId(CLIENT).build()); return d;
        }
        @Bean JdbcTemplate db() {
            var db = new JdbcTemplate(new org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder().generateUniqueName(true).setType(org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType.H2).build());
            // #region tables
            for (String s : """
                    CREATE TABLE device (
                      id VARCHAR(16) PRIMARY KEY, bike VARCHAR(8) UNIQUE,
                      state VARCHAR(8) NOT NULL);       -- ACTIVE, RETIRED
                    CREATE TABLE rental (
                      bike VARCHAR(8) PRIMARY KEY, rider VARCHAR(8) NOT NULL);
                    CREATE TABLE command (
                      id VARCHAR(40) PRIMARY KEY, device VARCHAR(16) NOT NULL,
                      asked_by VARCHAR(8) NOT NULL,     -- 누구의 부탁인지
                      until TIMESTAMP NOT NULL,
                      state VARCHAR(8) NOT NULL)        -- SENT DONE UNKNOWN
                    """.replaceAll("--.*", "").split(";")) db.execute(s);
            // #endregion
            for (String[] d : new String[][]{{"L-17", "B17", "ACTIVE"}, {"L-28", "B28", "ACTIVE"}, {"L-93", "B93", "RETIRED"}}) db.update("INSERT INTO device VALUES (?,?,?)", (Object[]) d);
            db.update("INSERT INTO rental VALUES ('B17', 'u1'), ('B28', 'u2')"); return db;
        }
    }

    @RestController static class Api {
        final JdbcTemplate db; Api(JdbcTemplate db) { this.db = db; }
        final Map<String, String> outbox = new ConcurrentHashMap<>();        // 장치마다 가져갈 명령

        // #region unlock
        /** 사람의 부탁. 이 사람이 이 자전거를 빌렸는지 보고 명령을 만들어요. */
        @PostMapping("/api/bikes/{bike}/unlock")
        ResponseEntity<String> unlock(@PathVariable String bike, Principal who) {
            var device = db.queryForList("""
                    SELECT d.id FROM device d JOIN rental r ON r.bike = d.bike
                     WHERE r.bike = ? AND r.rider = ? AND d.state = 'ACTIVE'
                    """, String.class, bike, who.getName());
            if (device.isEmpty()) return ResponseEntity.notFound().build();
            String id = UUID.randomUUID().toString();
            var until = Instant.now().plusSeconds(30);
            db.update("INSERT INTO command VALUES (?, ?, ?, ?, 'SENT')", id,
                    device.getFirst(), who.getName(),
                    java.sql.Timestamp.from(until));
            outbox.put(device.getFirst(), sign(id, device.getFirst(), until));
            return ResponseEntity.accepted().body(id);       // 202: 아직 안 끝남
        }
        // #endregion
        @GetMapping("/api/commands/{id}") String state(@PathVariable String id, Principal who) { return db.queryForObject("SELECT state FROM command WHERE id = ? AND asked_by = ?", String.class, id, who.getName()); }

        // #region device
        /** 장치가 자기 명령을 가져가요. 주소의 이름이 아니라 인증서의 이름으로 봐요. */
        @GetMapping("/devices/{id}/command")
        ResponseEntity<String> take(@PathVariable String id, Principal device) {
            if (!device.getName().equals(id))
                return ResponseEntity.notFound().build();
            return ResponseEntity.of(Optional.ofNullable(outbox.get(id)));
        }
        /** 장치의 보고. 그 장치에게 보낸 명령에만 결과를 적어요. */
        @PostMapping("/devices/{id}/reports/{command}")
        ResponseEntity<Void> report(@PathVariable String id,
                @PathVariable String command, Principal device) {
            int n = db.update("""
                    UPDATE command SET state = 'DONE'
                     WHERE id = ? AND device = ?
                       AND state IN ('SENT', 'UNKNOWN')
                    """, command, device.getName());
            return n == 1 ? ResponseEntity.noContent().build()
                    : ResponseEntity.notFound().build();
        }
        // #endregion
    }

    // #region sign
    /** 명령 하나: 번호, 받을 장치, 유효 시간. 종류도 적어 다른 토큰과 섞이지 않게 해요. */
    static String sign(String id, String device, Instant until) {
        var claims = JwtClaimsSet.builder().id(id).audience(List.of(device))
                .issuedAt(until.minusSeconds(30)).expiresAt(until)
                .claim("action", "UNLOCK").build();
        var head = JwsHeader.with(SignatureAlgorithm.RS256)
                .type("lock-command+jwt").build();
        return signer.encode(JwtEncoderParameters.from(head, claims))
                .getTokenValue();
    }
    // #endregion
    static JwtEncoder signer;

    // #region lock
    /** 가짜 자물쇠. 명령에 서명한 공개 키와, 처리한 명령의 번호를 기억해요. */
    static class Lock {
        final String id; final NimbusJwtDecoder reader;
        final Set<String> done = new HashSet<>();      // 꺼져도 남는 곳에 둬야 해요
        int motor;                                     // 모터가 움직인 횟수

        Lock(String id, Clock clock) throws Exception {
            this.id = id;
            var time = new JwtTimestampValidator(Duration.ofSeconds(5));
            time.setClock(clock);                      // 자물쇠 자신의 시계
            reader = NimbusJwtDecoder.withPublicKey(commands.toRSAPublicKey())
                    .validateType(false).build();
            reader.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    new JwtTypeValidator("lock-command+jwt"),
                    new JwtAudienceValidator(id), time));
        }
        String take(String command) {
            Jwt c;
            try { c = reader.decode(command); }
            catch (JwtException e) { return "거절"; }
            if (!done.add(c.getId())) return "이미 함";  // 다시 움직이지 않아요
            motor++;
            return "엶";
        }
        /** "이 번호 했어요?"에 답해요. 움직이지는 않아요. */
        String did(String command) {
            return done.contains(command) ? "했음" : "안 했음";
        }
    }
    // #endregion

    static String status(Web.Caller c, String method, String path) { return "" + c.send(method, path, null).status(); }

    public static void main(String[] args) throws Exception {
        String only = args.length > 0 ? args[0] : "";
        Tls.hosts("lock.internal.test"); portal = Keys.newKey(); commands = Keys.newKey(); var keys = new Keys(); signer = keys.encoder(keys.jwks(commands)); var people = keys.encoder(keys.jwks(portal));
        var ca = Tls.ca("자물쇠 공장"); var store = ca.issue("lock.internal.test", 30);
        SSLContext l17 = ca.client(ca.issue("L-17", 30)), l28 = ca.client(ca.issue("L-28", 30)), l93 = ca.client(ca.issue("L-93", 30));
        try (var s = Web.start(new Class<?>[]{Server.class, Api.class}, "server.ssl.key-store=" + store, "server.ssl.key-store-password=" + Tls.PASSWORD, "server.ssl.key-alias=it", "server.ssl.trust-store=" + store, "server.ssl.trust-store-password=" + Tls.PASSWORD, "server.ssl.client-auth=want")) {
            String at = "https://lock.internal.test:" + s.port(); var db = s.get(JdbcTemplate.class);
            var u1 = new Web.Caller(at, ca.client()).with(Mint.access(people, "u1", RETURN)); var u2 = new Web.Caller(at, ca.client()).with(Mint.access(people, "u2", RETURN));
            var d17 = new Web.Caller(at, l17); var d28 = new Web.Caller(at, l28); var d93 = new Web.Caller(at, l93);
            int[] w = {50, 8};
            row(w, "누가 무엇을 부르나", "답");
            row(w, "u1의 토큰: 자기가 빌린 B17 열기", status(u1, "POST", "/api/bikes/B17/unlock")); row(w, "u2의 토큰: u1이 빌린 B17 열기", status(u2, "POST", "/api/bikes/B17/unlock"));
            row(w, "L-17의 인증서: 사람처럼 B17 열기를 부탁", status(d17, "POST", "/api/bikes/B17/unlock")); row(w, "u1의 토큰: 자물쇠인 척 명령 가져가기", status(u1, "GET", "/devices/L-17/command"));
            row(w, "L-17의 인증서: 자기 명령 가져가기", status(d17, "GET", "/devices/L-17/command")); row(w, "L-28의 인증서: L-17의 명령 가져가기", status(d28, "GET", "/devices/L-17/command"));
            row(w, "L-93의 인증서(기한은 남음, 등록은 해제)", status(d93, "GET", "/devices/L-93/command"));

            var lock = new Lock("L-17", Clock.systemUTC()); var slow = new Lock("L-17", Clock.offset(Clock.systemUTC(), Duration.ofMinutes(-5)));
            String now = d17.get("/devices/L-17/command").body(), other = sign(UUID.randomUUID().toString(), "L-28", Instant.now().plusSeconds(30)), old = sign(UUID.randomUUID().toString(), "L-17", Instant.now().minusSeconds(60));
            String[] p = now.split("\\."); String forged = p[0] + "." + p[1] + "." + sign("x", "L-17", Instant.now().plusSeconds(30)).split("\\.")[2];
            say(""); row(w, "L-17 자물쇠에 온 명령", "한 일"); row(w, "방금 가져온 명령", lock.take(now)); row(w, "같은 명령이 한 번 더", lock.take(now)); row(w, "L-28에게 보낸 명령", lock.take(other));
            row(w, "1분 전에 끝난 명령", lock.take(old)); row(w, "서명을 바꿔 붙인 명령", lock.take(forged)); row(w, "모터가 움직인 횟수", lock.motor);
            row(w, "시계가 5분 느린 자물쇠에 1분 전에 끝난 명령", slow.take(old));

            // 결과 보고가 사라졌어요
            say(""); row(w, "자물쇠는 열렸는데 보고가 사라짐", "모터"); String asked = "SELECT state FROM command WHERE id = ?";
            var a = new Lock("L-17", Clock.systemUTC()); u1.post("/api/bikes/B17/unlock"); a.take(d17.get("/devices/L-17/command").body());
            u1.post("/api/bikes/B17/unlock"); a.take(d17.get("/devices/L-17/command").body()); row(w, "실패로 보고 새 명령을 만듦", a.motor + "번");
            var b = new Lock("L-17", Clock.systemUTC()); String id = u1.post("/api/bikes/B17/unlock").body(), sent = d17.get("/devices/L-17/command").body(); b.take(sent);
            // #region unknown
            db.update("UPDATE command SET state = 'UNKNOWN' "      // 실패라고 적지 않아요
                    + "WHERE id = ? AND state = 'SENT'", id);
            // #endregion
            String seen = db.queryForObject(asked, String.class, id);
            row(w, "같은 번호의 명령을 다시 보냄(" + b.take(sent) + ")", b.motor + "번"); row(w, "그 번호를 했는지 물어봄(" + b.did(id) + ")", b.motor + "번");
            d17.post("/devices/L-17/reports/" + id);
            say("서버의 기록: 보고가 없을 때 %s, 물어본 뒤 %s", seen, db.queryForObject(asked, String.class, id));
            say("L-28이 L-17의 명령에 결과를 적으려 하면: %s", status(d28, "POST", "/devices/L-28/reports/" + id));
        }
    }
}
