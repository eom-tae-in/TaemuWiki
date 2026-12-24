package ch30;

import static lab.Lab.*;

import java.util.*;
import javax.sql.DataSource;
import lab.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;

/** D06 이어서: @Transactional 메서드 안에서 DB를 바꾸고 Kafka로 보낼 때, 두 커밋이 어떤 순서로 어디까지 되는지 재요. */
public class TwoCommits {
    // #region service
    static class ReturnService {
        final JdbcTemplate jdbc; final KafkaTemplate<String, String> kafka;
        ReturnService(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka) {
            this.jdbc = jdbc; this.kafka = kafka;
        }

        @Transactional("transactionManager")               // DB 쪽 관리자를 골라요
        public void giveBack(String topic, String ride, Runnable trouble) {
            jdbc.update("UPDATE ride SET state = 'RETURNED' WHERE ride_id = ?",
                    ride);
            kafka.send(topic, "A:" + ride, "E1,200");      // Kafka 트랜잭션도 따라 열려요
            trouble.run();
        }
    }
    // #endregion

    @EnableAutoConfiguration @Import(ReturnService.class)
    static class App {
        @Bean JdbcTransactionManager transactionManager(DataSource db) { return new JdbcTransactionManager(db); }
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { die(args); return; }
        try (var pg = new Pg("two_commits", "returns")) {
            pg.run("ALTER TABLE ride ADD CONSTRAINT one_return UNIQUE (bike_id, state) DEFERRABLE INITIALLY DEFERRED");   // 커밋할 때 검사하는 제약
            for (int i = 1; i <= 5; i++) pg.run("INSERT INTO ride(tenant_id, ride_id, user_id, bike_id, state) VALUES ('A', ?, 'U1', ?, 'RIDING')", "R" + i, "B" + i);
            pg.run("INSERT INTO ride(tenant_id, ride_id, user_id, bike_id, state) VALUES ('A', 'R9', 'U1', 'B3', 'RETURNED')");      // R3의 커밋을 막을 줄
            String topic = topic("two-commits", 1), prefix = "tc-" + Long.toHexString(System.nanoTime()) + "-";
            say("%s%s%s%s", wide("", 32), wide("DB", 10), wide("토픽", 8), "부른 쪽이 본 것");
            try (var app = start(pg.schema, prefix)) {
                var s = app.getBean(ReturnService.class);
                row(pg, topic, "R1", "정상", s, () -> {});
                row(pg, topic, "R2", "메서드 안에서 예외", s, () -> { throw new IllegalStateException("업무 오류"); });
                row(pg, topic, "R3", "DB 커밋이 실패", s, () -> {});
                // #region fence
                row(pg, topic, "R4", "DB 커밋 뒤 Kafka 커밋이 실패", s, () -> {
                    // 같은 transactional.id를 새로 켜서 먼저 것을 막아요(펜싱)
                    try (var other = producer("transactional.id", prefix + "0")) {
                        other.initTransactions();
                    }
                });
                // #endregion
            }
            spawn(TwoCommits.class, pg.schema, topic, prefix).waitFor();
            say("%s%s%s프로세스가 죽음", wide("두 커밋 사이에서 죽음", 32), wide(pg.rows("SELECT state FROM ride WHERE ride_id = 'R5'").get(0), 10), wide(count(topic, "R5"), 8));
        }
    }

    static org.springframework.context.ConfigurableApplicationContext start(String schema, String prefix) {
        return new SpringApplicationBuilder(App.class).properties("logging.level.root=off")
                .run("--spring.datasource.url=" + Pg.URL + "&currentSchema=" + schema, "--spring.kafka.producer.transaction-id-prefix=" + prefix);
    }

    /** DB 커밋은 끝났고 Kafka 커밋은 아직인 순간에 죽어요. */
    static void die(String[] a) {
        start(a[0], a[2] + "x").getBean(ReturnService.class).giveBack(a[1], "R5", () -> TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public int getOrder() { return 0; }                       // Kafka보다 먼저 불려요
            @Override public void afterCommit() { Runtime.getRuntime().halt(137); }
        }));
    }

    static void row(Pg pg, String topic, String ride, String what, ReturnService s, Runnable trouble) throws Exception {
        String seen; try { s.giveBack(topic, ride, trouble); seen = "성공"; } catch (Exception e) { seen = e.getClass().getSimpleName(); }
        say("%s%s%s%s", wide(what, 32), wide(pg.rows("SELECT state FROM ride WHERE ride_id = ?", ride).get(0), 10), wide(count(topic, ride), 8), seen);
    }
    static String count(String topic, String ride) { return all(topic, "isolation.level", "read_committed").stream().filter(r -> r.key().endsWith(ride)).count() + "건"; }
}
