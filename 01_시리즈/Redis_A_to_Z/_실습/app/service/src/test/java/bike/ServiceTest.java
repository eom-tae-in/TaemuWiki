package bike;

import bike.approval.*;
import bike.outbox.OutboxRelay;
import bike.reward.*;
import bike.view.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.*;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.mysql.MySQLContainer;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/** 진짜 MySQL과 Redis로 지키는 약속들. 이 시험이 깨지면 합치지 않아요. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {"bike.relay.on=false", "bike.settle.cron=-", "BIKE_DB_PASSWORD=unused"})
class ServiceTest {
    static final MySQLContainer mysql = new MySQLContainer("mysql:8.4.13").withDatabaseName("bike");
    static final GenericContainer<?> redis = new GenericContainer<>("redis:8.2.13").withExposedPorts(6379);
    static { mysql.start(); redis.start(); }

    @DynamicPropertySource static void where(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", mysql::getJdbcUrl); r.add("spring.datasource.username", mysql::getUsername); r.add("spring.datasource.password", mysql::getPassword);
        r.add("spring.data.redis.host", redis::getHost); r.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }
    @Autowired ApprovalService rides; @Autowired OutboxRelay relay; @Autowired SharedCache cache; @Autowired BikeView view;
    @Autowired RewardLedger ledger; @Autowired SettleJob job; @Autowired JdbcClient db; @Autowired StringRedisTemplate template;

    @BeforeEach void clean() {
        for (String t : List.of("outbox", "approval", "bike", "rider", "ride", "reward", "balance", "settle_run")) db.sql("DELETE FROM " + t).update();
        template.delete(List.of("lab05:{A:B17}:rev", "lab05:{A:B17}:snap"));
        db.sql("INSERT INTO bike VALUES ('A','B17','AVAILABLE',7),('A','B18','AVAILABLE',7),('B','B17','AVAILABLE',7)").update();
        db.sql("INSERT INTO rider VALUES ('A','U1'),('A','U2')").update();
    }
    private Answer ask(String tenant, String rider, String key, String bike) { return rides.answer(new ApprovalService.Command(tenant, rider, key, bike)); }

    // #region contract
    @Test void 같은_요청은_처음_답을_돌려줘요() {
        Answer first = ask("A", "U1", "k1", "B17");
        assertEquals(201, first.status());
        assertEquals(first, ask("A", "U1", "k1", "B17"));                 // 다시 보내도 그대로
        assertEquals("KEY_REUSED", ask("A", "U1", "k1", "B18").why());    // 번호를 돌려쓰면
        assertEquals("BIKE_UNAVAILABLE", ask("A", "U2", "k2", "B17").why());
        assertEquals(403, ask("B", "U1", "k1", "B17").status());          // 다른 지역
    }

    @Test void 반납한_뒤에도_옛_번호는_옛_답이에요() {
        Answer first = ask("A", "U1", "k1", "B17");
        assertEquals(9, rides.giveBack("A", "B17", 8));
        assertEquals(10, ask("A", "U2", "k3", "B17").version());
        assertEquals(first, ask("A", "U1", "k1", "B17"));
    }

    @Test void 백_번을_한꺼번에_눌러도_한_번만_빌려요() throws Exception {
        var gate = new CyclicBarrier(20); var got = new ArrayList<Future<Answer>>();
        try (var pool = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < 100; i++) {
                String key = "k" + i;
                got.add(pool.submit(() -> { gate.await(); return ask("A", "U1", key, "B17"); }));
            }
        }
        int ok = 0; for (var g : got) if (g.get().status() == 201) ok++;
        assertEquals(1, ok);
        assertEquals(1, count("SELECT COUNT(*) FROM approval"));
    }

    @Test void 늦은_옛값은_화면에_못_돌아와요() {
        cache.changed(new Bike("A", "B17", 7, "AVAILABLE"));
        Bike late = view.source("A", "B17");                              // 7을 읽고 멈췄어요
        ask("A", "U1", "k1", "B17"); relay.once();
        assertEquals("STALE", cache.fill(late));
        assertEquals(8, view.look("A", "B17").version());
    }

    @Test void 정산은_두_번_불러도_한_번만_줘요() {
        LocalDate day = LocalDate.of(2026, 12, 23);
        db.sql("INSERT INTO ride VALUES ('A','T1','U1','2026-12-23 08:00')").update();
        assertEquals(1, job.run("A", day, "s1"));
        assertEquals(0, job.run("A", day, "s2"));
        assertFalse(ledger.pay(new RewardLedger.Ride("A", "T1", "U1")));
        assertEquals(200, count("SELECT points FROM balance"));
    }
    // #endregion
    private int count(String sql) { return db.sql(sql).query(Integer.class).single(); }
}
