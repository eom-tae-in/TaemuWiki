package moduta;

import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import static org.junit.jupiter.api.Assertions.*;

/** 통합 시험: 진짜 PostgreSQL에서 업무의 약속을 확인해요. 도커가 있어야 해요. */
@Testcontainers
@SpringBootTest(properties = {"app.role=api", "spring.flyway.enabled=true", "spring.flyway.locations=classpath:db/migration,classpath:db/lab", "management.server.port="})
class RideFlowTest {
    @Container @ServiceConnection static final PostgreSQLContainer pg = new PostgreSQLContainer("postgres:17");
    @Autowired Rides rides; @Autowired Rewards rewards; @Autowired JdbcClient db;

    int count(String sql, Object... args) { return db.sql(sql).params(args).query(Integer.class).single(); }

    @Test void 같은_키가_동시에_열_번_와도_대여는_하나() throws Exception {
        var got = together(10, i -> rides.reserveOnce(rides, "K1", "U1", "A", "B17").id());
        assertEquals(1, new HashSet<>(got).size());
        assertEquals(1, count("select count(*) from rides where region = 'A' and bike_id = 'B17'"));
        assertEquals(1, count("select count(*) from commands c join rides r on r.id = c.ride_id where r.bike_id = 'B17'"));
        assertTrue(rides.bike("B", "B17").orElseThrow().contains("AVAILABLE v3"));              // B 지역의 같은 번호는 그대로
    }

    @Test void 자전거_한_대를_열_명이_눌러도_한_명만() throws Exception {
        var got = together(10, i -> { try { return rides.reserveOnce(rides, "K" + i, "V" + i, "A", "B18").id(); } catch (Rides.Refused e) { return e.getMessage(); } });
        assertEquals(9, got.stream().filter("BIKE_NOT_AVAILABLE"::equals).count());
    }

    @Test void 같은_키로_다른_자전거를_달라면_거절() {
        rides.reserveOnce(rides, "K9", "V20", "A", "L1");
        assertEquals("KEY_REUSED_WITH_OTHER_REQUEST", assertThrows(Rides.Refused.class, () -> rides.reserveOnce(rides, "K9", "V20", "A", "L2")).getMessage());
    }

    @Test void 반납_사건이_여러_번_와도_포인트는_한_번() {
        var ride = rides.reserveOnce(rides, "K1", "V30", "A", "L3");
        db.sql("update rides set status = 'RIDING' where id = ?").param(ride.id()).update();
        assertEquals("ACCEPTED", rewards.receive("E1", "A", ride.id(), "S1"));
        assertEquals("ALREADY_HAVE", rewards.receive("E1", "A", ride.id(), "S1"));
        assertEquals("ACCEPTED", rewards.receive("E2", "A", ride.id(), "S1"));                  // 번호가 다른 같은 반납
        assertEquals("DIFFERENT_BODY", rewards.receive("E1", "A", ride.id(), "S9"));
        while (rewards.payNext()) { }
        assertEquals(200, rides.points("V30").orElseThrow());
        assertEquals(1, count("select count(*) from ledger where ride_id = ?", ride.id()));
        assertEquals(1, count("select count(*) from suspicious_events where event_id = 'E1'"));
    }

    static List<String> together(int n, java.util.function.IntFunction<String> work) throws Exception {
        var gate = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(n)) {
            var all = new ArrayList<Future<String>>();
            for (int i = 0; i < n; i++) { int k = i; all.add(pool.submit(() -> { gate.await(); return work.apply(k); })); }
            gate.countDown();
            var out = new ArrayList<String>(); for (var f : all) out.add(f.get()); return out;
        }
    }
}
