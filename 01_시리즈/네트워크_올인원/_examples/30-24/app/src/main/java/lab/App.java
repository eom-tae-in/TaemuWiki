package lab;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.http.*;
import java.time.Instant;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** 자전거 대여 서비스. HTTP 상태 코드의 장애(30-24부터 30-34까지)를 일부러 내 보는 앱이에요 */
@SpringBootApplication @RestController
public class App {
    static final Logger log = LoggerFactory.getLogger("대여");
    static final boolean NEW = "2".equals(System.getenv("VERSION"));                                  // 새 버전은 REFUNDED라는 상태를 하나 더 알아요
    static final SecretKeySpec KEY = new SecretKeySpec("practice-only-key-32-bytes-long!".getBytes(), "HmacSHA256");  // 연습용. 진짜 키는 코드에 적지 않아요
    enum StatusV1 { WAITING, PAID }
    enum StatusV2 { WAITING, PAID, REFUNDED }
    record Order(int id, String bike, int price, Enum<?> status) {}
    record Wish(Integer bike, Integer day, String who) {}
    final JdbcClient db; App(JdbcClient db) { this.db = db; }
    public static void main(String[] a) { SpringApplication.run(App.class, a); }

    @Bean SecurityFilterChain rules(HttpSecurity http) throws Exception {
        return http.csrf(c -> c.disable()).authorizeHttpRequests(r -> r.requestMatchers("/mine").authenticated().requestMatchers("/admin/**").hasAuthority("SCOPE_admin").anyRequest().permitAll())
            .oauth2ResourceServer(o -> o.jwt(j -> {})).build(); }
    @Bean JwtDecoder decoder() { return NimbusJwtDecoder.withSecretKey(KEY).build(); }

    @GetMapping("/health") String health() { return "ok\n"; }
    // 30-24  주소에 적힌 조건을 그대로 돌려줘요
    @GetMapping("/search") Map<String, String> search(@RequestParam Map<String, String> all, @RequestParam(required = false) Integer page) { return all; }
    // 30-25  회사끼리 쓰는 열쇠. 밑줄이 든 헤더 이름을 써요
    @GetMapping("/partner") ResponseEntity<String> partner(@RequestHeader(name = "api_key", required = false) String key) {
        if ("practice".equals(key)) return ResponseEntity.ok("ok\n");
        log.warn("열쇠가 {}", key == null ? "없음" : "틀림"); return ResponseEntity.status(401).header("WWW-Authenticate", "ApiKey").body("no key\n"); }
    // 30-25, 30-26  연습용 토큰을 줘요.  /token?who=mina&scope=admin&sec=60
    @GetMapping("/token") String token(@RequestParam String who, @RequestParam(defaultValue = "rent") String scope, @RequestParam(defaultValue = "600") long sec) {
        var now = Instant.now(); var c = JwtClaimsSet.builder().subject(who).claim("scope", scope).issuedAt(now.minusSeconds(3600)).expiresAt(now.plusSeconds(sec)).build();
        return new NimbusJwtEncoder(new ImmutableSecret<>(KEY)).encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), c)).getTokenValue(); }
    @GetMapping("/mine") String mine(java.security.Principal me) { return me.getName() + "\n"; }
    @GetMapping("/admin/sales") String sales() { return "8000\n"; }
    // 30-29  하루에 한 명만 빌려요. late는 저장한 뒤 답을 늦추는 시간이에요
    @PostMapping("/reservations") ResponseEntity<?> reserve(@RequestBody Wish w, @RequestHeader(name = "Idempotency-Key", required = false) String idem, @RequestParam(defaultValue = "0") long late) throws Exception {
        try { db.sql("insert into reservations (bike, day_no, who, idem) values (?, ?, ?, ?)").params(w.bike, w.day, w.who, idem).update(); log.info("예약함 {}", w); Thread.sleep(late); return ResponseEntity.status(201).body(w); }
        catch (DuplicateKeyException e) {
            var mine = idem == null ? 0 : db.sql("select count(*) from reservations where idem = ?").param(idem).query(Integer.class).single();
            if (mine == 1) { log.info("같은 열쇠라 앞의 답을 다시 줌 {}", w); return ResponseEntity.status(201).header("Idempotent-Replayed", "true").body(w); }
            log.info("이미 있음 {}", w); var p = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "그날은 이미 예약됐어요"); return ResponseEntity.status(409).body(p); } }
    // 30-31  주문 하나를 읽어요. 모르는 상태가 적혀 있으면 실패해요
    @GetMapping("/orders/{id}") Order order(@PathVariable int id) {
        return db.sql("select * from orders where id = ?").param(id).query((r, n) -> new Order(r.getInt("id"), r.getString("bike"), r.getInt("price"),
            NEW ? StatusV2.valueOf(r.getString("status")) : StatusV1.valueOf(r.getString("status")))).optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)); }
    @PostMapping("/orders/{id}/refund") String refund(@PathVariable int id) {
        if (!NEW) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        db.sql("update orders set status = 'REFUNDED' where id = ?").param(id).update(); return "환불함\n"; }
    // 30-32  답의 머리에 kb만큼의 쿠키를 붙여요.  /die 는 답을 만들다가 앱이 갑자기 꺼져요
    @GetMapping("/profile") String profile(@RequestParam(defaultValue = "1") int kb, HttpServletResponse out) {
        for (int i = 0; i < kb; i++) out.addHeader("Set-Cookie", "badge" + i + "=" + "x".repeat(1000)); log.info("프로필 200"); return "ok\n"; }
    @GetMapping("/die") String die() { Runtime.getRuntime().halt(137); return ""; }
    // 30-33, 30-34  오래 걸리는 보고서
    @GetMapping("/report") String report(@RequestParam(defaultValue = "5000") long ms) throws Exception {
        log.info("보고서 시작"); Thread.sleep(ms); log.info("보고서 끝"); return "report by " + System.getenv("NAME") + "\n"; }
}
