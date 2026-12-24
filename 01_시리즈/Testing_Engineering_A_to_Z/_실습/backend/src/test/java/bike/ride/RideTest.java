package bike.ride;

import broken.ride.Defects;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.mysql.MySQLContainer;

import java.lang.annotation.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/** 11부의 테스트가 함께 쓰는 것. 진짜 MySQL, 우리가 돌리는 시계, 순서대로 나오는 번호예요. */
@Target(ElementType.TYPE) @Retention(RetentionPolicy.RUNTIME)
@ActiveProfiles("ride") @Import({RideTest.Config.class, Defects.class})
public @interface RideTest {
    @TestConfiguration(proxyBeanMethods = false)
    class Config {
        static final MySQLContainer DB = new MySQLContainer("mysql:8.4");
        @Bean @ServiceConnection MySQLContainer rideDb() { return DB; }
        @Bean @Primary Hands rideClock() { return new Hands(); }
        @Bean @Primary Numbers rideNumbers() { return new Numbers(); }
        @Bean @Primary Supplier<String> approvalIds(Numbers n) { return () -> n.next("A"); }
    }
    /** 테스트가 바늘을 돌리는 시계. */
    class Hands extends Clock {
        private volatile Instant now = Instant.EPOCH;
        public void set(String time) { now = Instant.ofEpochSecond(Times.at(time)); }
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }
    /** A1, D1, R1, E1처럼 읽기 쉬운 번호. */
    class Numbers implements Ids {
        private final Map<String, AtomicInteger> last = new ConcurrentHashMap<>();
        @Override public String next(String kind) { return kind + last.computeIfAbsent(kind, k -> new AtomicInteger()).incrementAndGet(); }
        void restart() { last.clear(); }
    }
    class Times {
        /** 2026년 5월 18일 한국 시각. "10:15:37"처럼 적어요. */
        public static long at(String time) { return OffsetDateTime.parse("2026-05-18T" + time + "+09:00").toEpochSecond(); }
    }
    class Data {
        static final String[] TABLES = {"ride_outbox", "fee_correction", "fee_charge", "ride", "unlock_command", "event_conflict", "reward_grant", "inbox", "wallet", "attempt_log", "approval", "bike"};
        static void empty(JdbcClient jdbc) {
            for (String t : TABLES) jdbc.sql("DELETE FROM " + t).update();
            jdbc.sql("INSERT INTO bike VALUES ('A','B17','AVAILABLE',7), ('B','B17','AVAILABLE',7)").update();
            jdbc.sql("INSERT INTO wallet VALUES ('A','U1',1000,7), ('B','U9',1000,7)").update();
        }
        /** 09:00:37에 빌려 아직 타고 있는 R1. 지역 A의 U1과 지역 B의 U9이 하나씩이에요. */
        static void riding(JdbcClient jdbc) {
            empty(jdbc);
            for (String[] who : new String[][]{{"A", "U1"}, {"B", "U9"}}) {
                jdbc.sql("UPDATE bike SET bike_state = 'HELD', version_no = 8 WHERE tenant_id = ?").param(who[0]).update();
                jdbc.sql("INSERT INTO approval VALUES (?, 'A1', ?, 'APPROVE', 'k1', 'B17', 8)").params(who[0], who[1]).update();
                jdbc.sql("INSERT INTO ride VALUES (?, 'R1', 'A1', ?, 'B17', 8, ?, NULL)").params(who[0], who[1], Times.at("09:00:37")).update();
            }
        }
        /** "1:200 2:200"처럼 구간과 돈을 적어요. */
        static String rows(JdbcClient jdbc, String table, String tenant) {
            return String.join(" ", jdbc.sql("SELECT CONCAT(block_no, ':', won) FROM " + table + " WHERE tenant_id = ? AND ride_id = 'R1' ORDER BY block_no").param(tenant).query(String.class).list());
        }
        static int count(JdbcClient jdbc, String table) { return jdbc.sql("SELECT COUNT(*) FROM " + table).query(Integer.class).single(); }
        static String bike(JdbcClient jdbc, String tenant) { return jdbc.sql("SELECT CONCAT(bike_state, ' ', version_no) FROM bike WHERE tenant_id = ? AND bike_id = 'B17'").param(tenant).query(String.class).single(); }
        static int points(JdbcClient jdbc, String tenant) { return jdbc.sql("SELECT points FROM wallet WHERE tenant_id = ?").param(tenant).query(Integer.class).single(); }
    }
}
