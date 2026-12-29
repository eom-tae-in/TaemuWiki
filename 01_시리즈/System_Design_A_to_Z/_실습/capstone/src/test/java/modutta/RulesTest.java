package modutta;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import java.util.stream.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import modutta.reward.RewardService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 업무 규칙 일곱 가지를 시험으로 적었어요. 진짜 PostgreSQL이 있어야 돌아요.
 *  돌리기: ./box up pg 를 한 뒤 bash scripts/56-rules.sh */
@SpringBootTest(properties = {"modutta.device.confirm-within=1s", "modutta.device.review-after=60s", "modutta.map.enabled=true", "modutta.map.cached=false"})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "PG_URL", matches = ".+")
class RulesTest {
    @Autowired MockMvcTester http; @Autowired JdbcClient db; @Autowired RewardService rewards;
    static final List<String> commands = new CopyOnWriteArrayList<>();       // 가짜 장치가 받은 명령의 번호
    static final Set<String> refuse = ConcurrentHashMap.newKeySet();         // 처음 한 번은 받지 않을 자전거

    @DynamicPropertySource static void device(DynamicPropertyRegistry p) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/commands", x -> { try (x) {
            String body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            commands.add(cut(body, "\"command_id\":\"([^\"]*)\""));
            x.sendResponseHeaders(refuse.remove(cut(body, "\"bike_id\":\"([^\"]*)\"")) ? 503 : 202, -1);
        } });
        s.createContext("/notices", x -> { try (x) { x.sendResponseHeaders(200, -1); } });
        s.start();
        p.add("modutta.device.url", () -> "http://127.0.0.1:" + s.getAddress().getPort());
        p.add("modutta.map.db-url", () -> System.getenv("PG_URL").replaceAll("\\?.*", ""));
    }

    // #region rule1
    @Test void I1_동시에_눌러도_주인은_한_명() throws Exception {
        bike("T1");
        var codes = together(20, n -> hold(n % 2 == 0 ? "lab-a-u1" : "lab-a-u2", "T1-" + n, "T1").code());
        assertThat(codes).containsOnly(202, 409).containsOnlyOnce(202);
        assertThat(count("rides WHERE bike_id = 'T1'")).isEqualTo(1);
    }
    // #endregion

    // #region rule2
    @Test void I2_같은_키는_같은_결정() throws Exception {
        bike("T2"); bike("T2b");
        var rides = together(5, n -> hold("lab-a-u1", "T2-key", "T2").ride());   // 답을 못 받아 다시 누른 셈
        assertThat(new HashSet<>(rides)).hasSize(1).doesNotContain("");
        assertThat(count("rides WHERE bike_id = 'T2'")).isEqualTo(1);
        assertThat(hold("lab-a-u1", "T2-key", "T2b").code()).isEqualTo(422);     // 같은 키, 다른 자전거
    }
    // #endregion

    // #region rule3
    @Test void I3_확인이_없으면_모름으로_두고_안_내줘요() {
        bike("T3"); String ride = hold("lab-a-u1", "T3-1", "T3").ride();
        soon("UNKNOWN", () -> state(ride));                     // 장치가 받기만 하고 확인을 안 보내요
        assertThat(hold("lab-a-u2", "T3-2", "T3").code()).isEqualTo(409);
        assertThat(report(ride, "UNLOCKED")).isEqualTo("APPLIED");
        assertThat(state(ride)).isEqualTo("ACTIVE");
    }
    // #endregion

    // #region rule4
    @Test void I4_지도에_보여도_원본이_정해요() {
        db.sql("INSERT INTO stations VALUES ('A', 'S9', '시험 대여소', 127.505, 37.505)").update(); bike("T4", "S9");
        assertThat(near()).contains("\"bikes\":1");             // U1의 화면에는 한 대가 보여요
        assertThat(hold("lab-a-u2", "T4-2", "T4").code()).isEqualTo(202);
        assertThat(hold("lab-a-u1", "T4-1", "T4").code()).isEqualTo(409);        // 옛 화면을 믿고 눌렀어요
        assertThat(count("rides WHERE bike_id = 'T4'")).isEqualTo(1);
    }
    // #endregion

    // #region rule5
    @Test void I5_반납_하나에_지급도_하나() {
        bike("T5"); int before = points("A", "U1"); String ride = ridden("lab-a-u1", "T5"); long id = number(ride);
        soon(before + 200, () -> points("A", "U1"));
        var old = db.sql("SELECT event_id, body_hash FROM received_events JOIN outbox USING (event_id) WHERE ride_id = ?").param(id).query().singleRow();
        var e1 = (UUID) old.get("event_id"); String body = (String) old.get("body_hash");
        assertThat(rewards.onReturned("A", e1, id, "U1", body)).hasToString("SEEN");                         // 같은 사건
        assertThat(rewards.onReturned("A", UUID.randomUUID(), id, "U1", body)).hasToString("ALREADY_GRANTED"); // 새 번호, 같은 반납
        assertThat(rewards.onReturned("A", e1, id, "U1", "changed")).hasToString("CONFLICT");                // 같은 번호, 다른 내용
        assertThat(points("A", "U1")).isEqualTo(before + 200);
    }
    // #endregion

    // #region rule6
    @Test void I6_B에서는_A의_것이_안_보여요() {
        bike("T6"); db.sql("INSERT INTO bikes(tenant_id, bike_id) VALUES ('B', 'T6')").update();
        String ride = hold("lab-a-u1", "T6-1", "T6").ride();
        assertThat(get("lab-b-u1", "/v1/ride-intents/" + ride)).isEqualTo(404);  // B에도 U1이 있어요
        assertThat(get("lab-b-op", "/v1/ops/A/rides?state=HELD")).isBetween(400, 499);
        assertThat(hold("lab-b-u1", "T6-1", "T6").code()).isEqualTo(202);        // 같은 번호, 같은 키라도 B의 것
    }
    // #endregion

    // #region rule7
    @Test void I7_맡은_서버가_멈춰도_이어받아요() {
        bike("T7"); refuse.add("T7");                           // 첫 명령은 장치에 안 닿아요
        String ride = hold("lab-a-u1", "T7-1", "T7").ride(); String c = command(ride);
        soon(2L, () -> commands.stream().filter(c::equals).count());             // 임대 5초가 끝나면 같은 번호로 다시
        report(ride, "UNLOCKED"); giveBack("lab-a-u1", ride); report(ride, "LOCKED");
        assertThat(count("outbox WHERE ride_id = " + number(ride))).isEqualTo(1);   // 반납과 함께 남은 사건
        soon(0L, () -> count("outbox WHERE done_at IS NULL"));
    }
    // #endregion

    // #region check
    /** 시험이 끝날 때마다 표 전체를 대사해요. 56-check.sql의 첫 문장이에요. */
    @AfterEach void 대사() throws Exception {
        String sql = Files.readString(Path.of("../sql/56-check.sql")).split(";")[0];
        assertThat(db.sql(sql).query(String.class).list()).allMatch(l -> l.endsWith(": 0"));
    }
    // #endregion

    // ── 아래는 도우미예요 ──
    record Said(int code, String ride) {}
    void bike(String id) { bike(id, null); }
    void bike(String id, String station) { db.sql("INSERT INTO bikes(tenant_id, bike_id, station_id) VALUES ('A', ?, ?)").params(id, station).update(); }
    Said hold(String token, String key, String bike) {
        var r = http.post().uri("/v1/ride-intents").header("Authorization", "Bearer " + token).header("Idempotency-Key", key)
            .contentType(APPLICATION_JSON).content("{\"bike_id\":\"" + bike + "\"}").exchange();
        return new Said(r.getResponse().getStatus(), cut(text(r), "\"ride_id\":\"(R\\d+)\""));
    }
    int get(String token, String uri) { return http.get().uri(uri).header("Authorization", "Bearer " + token).exchange().getResponse().getStatus(); }
    String near() { return text(http.get().uri("/v1/stations/nearby?lon=127.505&lat=37.505").header("Authorization", "Bearer lab-a-u1").exchange()); }
    void giveBack(String token, String ride) { http.post().uri("/v1/rides/" + ride + "/return").header("Authorization", "Bearer " + token).exchange(); }
    String ridden(String token, String bike) {
        String ride = hold(token, bike + "-1", bike).ride(); report(ride, "UNLOCKED"); giveBack(token, ride); report(ride, "LOCKED"); return ride;
    }
    /** 장치가 서명을 붙여 결과를 알려 온 셈이에요 */
    String report(String ride, String result) {
        var c = db.sql("SELECT 'C' || c.id AS id, bike_id, generation FROM lock_commands c JOIN rides r ON r.id = c.ride_id WHERE r.id = ?").param(number(ride)).query().singleRow();
        String body = "{\"command_id\":\"%s\",\"bike_id\":\"%s\",\"generation\":%s,\"result\":\"%s\"}".formatted(c.get("id"), c.get("bike_id"), c.get("generation"), result);
        try {
            var mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec("lab-device-secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return text(http.post().uri("/internal/device/reports").contentType(APPLICATION_JSON).content(body)
                .header("X-Signature", HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)))).exchange());
        } catch (java.security.GeneralSecurityException e) { throw new IllegalStateException(e); }
    }
    static String text(org.springframework.test.web.servlet.assertj.MvcTestResult r) {
        try { return r.getResponse().getContentAsString(StandardCharsets.UTF_8); } catch (java.io.UnsupportedEncodingException e) { throw new IllegalStateException(e); }
    }
    static String cut(String s, String pattern) { var m = java.util.regex.Pattern.compile(pattern).matcher(s); return m.find() ? m.group(1) : ""; }
    static long number(String ride) { return Long.parseLong(ride.substring(1)); }
    String state(String ride) { return db.sql("SELECT state FROM rides WHERE id = ?").param(number(ride)).query(String.class).single(); }
    String command(String ride) { return db.sql("SELECT 'C' || id FROM lock_commands WHERE ride_id = ?").param(number(ride)).query(String.class).single(); }
    int points(String tenant, String user) { return db.sql("SELECT points FROM balances WHERE tenant_id = ? AND user_id = ?").params(tenant, user).query(Integer.class).single(); }
    long count(String from) { return db.sql("SELECT count(*) FROM " + from).query(Long.class).single(); }
    static <T> List<T> together(int n, java.util.function.IntFunction<T> work) throws Exception {
        try (var pool = Executors.newFixedThreadPool(n)) {
            var gate = new CountDownLatch(1);
            var all = IntStream.range(0, n).mapToObj(i -> pool.submit(() -> { gate.await(); return work.apply(i); })).toList();
            gate.countDown(); var out = new ArrayList<T>(); for (var f : all) out.add(f.get()); return out;
        }
    }
    static <T> void soon(T want, Supplier<T> look) {            // 10초까지 기다려요
        long end = System.nanoTime() + 10_000_000_000L; T last = null;
        while (System.nanoTime() < end) { last = look.get(); if (want.equals(last)) return; try { MILLISECONDS.sleep(50); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
        assertThat(last).as("10초를 기다린 값").isEqualTo(want);
    }
}
