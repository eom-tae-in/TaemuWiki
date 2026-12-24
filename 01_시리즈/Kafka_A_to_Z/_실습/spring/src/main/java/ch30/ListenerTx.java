package ch30;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import lab.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.ContainerCustomizer;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.event.*;
import org.springframework.kafka.listener.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;

/** 컨테이너가 Kafka 트랜잭션을 열고, 리스너가 DB 트랜잭션을 열어요. 어디서 실패하면 무엇이 남는지 봐요. */
public class ListenerTx {
    static String how, out, prefix; static final AtomicInteger calls = new AtomicInteger();

    // #region app
    @EnableAutoConfiguration
    static class App {
        final DataSource db; final KafkaTemplate<String, String> kafka;
        App(DataSource db, KafkaTemplate<String, String> kafka) {
            this.db = db; this.kafka = kafka;
        }

        @KafkaListener(topics = "${topic}", groupId = "${group}")      // 1. 컨테이너가 Kafka 트랜잭션을 열고
        @Transactional("transactionManager")                           // 2. 그 안에서 DB 트랜잭션을 열어요
        public void on(ConsumerRecord<String, String> r) throws Exception {
            calls.incrementAndGet();
            pay(r);
            kafka.send(out, r.key(), "지급함");        // 결과도 컨테이너의 트랜잭션에 들어가요
            trouble();
        }                                               // 3. DB 커밋, 4. 오프셋과 결과를 Kafka 커밋
        // #endregion

        void pay(ConsumerRecord<String, String> r) throws Exception {
            if (how.startsWith("plus")) new JdbcTemplate(db).update("INSERT INTO balance VALUES ('A','U1',200) ON CONFLICT (tenant_id, user_id) DO UPDATE SET points = balance.points + 200");
            else Rewards.apply(DataSourceUtils.getConnection(db), Rewards.Event.of(r));
        }
        void trouble() {
            if (calls.get() > 1) return;                                                                      // 처음 한 번만 고장 나요
            if (how.endsWith("throw")) throw new IllegalStateException("업무 오류");
            if (how.endsWith("die") || how.contains("fence")) TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() {                                                         // DB 커밋은 됐고 Kafka 커밋은 아직
                    if (how.endsWith("die")) { System.out.println(calls); System.out.flush(); Runtime.getRuntime().halt(137); }
                    try (var other = producer("transactional.id", prefix + "0")) { other.initTransactions(); }    // 같은 이름을 새로 켜서 막아요
                }
            });
        }
        @Bean JdbcTransactionManager transactionManager(DataSource db) { return new JdbcTransactionManager(db); }
    }

    // #region restart
    static class Restarting extends App {
        Restarting(DataSource db, KafkaTemplate<String, String> kafka) {
            super(db, kafka);
        }

        @Bean ContainerCustomizer<Object, Object,
                ConcurrentMessageListenerContainer<Object, Object>>
                stopWhenFenced() {
            return c -> c.getContainerProperties().setStopContainerWhenFenced(true);
        }
        @EventListener void stopped(ConsumerStoppedEvent e) {
            if (e.getReason() == ConsumerStoppedEvent.Reason.FENCED)
                e.getSource(MessageListenerContainer.class).start();
        }
    }
    // #endregion

    static void app(String[] a) throws Exception {
        how = a[1]; out = a[4]; prefix = a[3] + "-" + ProcessHandle.current().pid() + "-";
        var app = new SpringApplicationBuilder(how.endsWith("restart") ? Restarting.class : App.class).properties("logging.level.root=off").run("--topic=" + a[2], "--group=" + a[3],
                "--spring.datasource.url=" + Pg.URL + "&currentSchema=" + a[5], "--spring.kafka.producer.transaction-id-prefix=" + prefix,
                "--spring.kafka.consumer.properties.session.timeout.ms=6000");
        long until = System.nanoTime() + 5_000_000_000L;
        while (System.nanoTime() < until && !Objects.equals(saved(a[3], a[2], 0), end(a[2], 0))) Thread.sleep(200);
        System.out.println(calls); app.close();
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { app(args); return; }
        say("%s%s%s%s%s", wide("", 40), wide("호출", 8), wide("잔액", 8), wide("결과 토픽", 11), "저장된 위치");
        row("리스너가 예외", "inbox-throw", 1);
        row("두 커밋 사이에서 죽음, 그냥 더하기", "plus-die", 1);
        row("두 커밋 사이에서 죽음, 수신 기록 있음", "inbox-die", 1);
        row("Kafka 커밋이 막힘(펜싱), 반납 3건", "inbox-fence", 3);
        row("펜싱 때 멈추고 다시 켜게 함, 반납 3건", "inbox-fence-restart", 3);
    }

    static void row(String what, String how, int records) throws Exception {
        String topic = topic("listener-tx", 1), out = topic("granted", 1), group = group("listener-tx");
        try (var pg = new Pg("listener_tx", "rewards"); var p = producer()) {
            for (int i = 1; i <= records; i++) send(p, topic, 0, "A:R" + i, "E" + i + ",200");
            int calls = 0;
            for (String step : how.endsWith("die") ? List.of(how, "inbox-ok".replace("inbox", how.split("-")[0])) : List.of(how)) {
                var child = spawn(ListenerTx.class, "app", step, topic, group, out, pg.schema);
                calls += Integer.parseInt(new String(child.getInputStream().readAllBytes()).strip()); child.waitFor();
            }
            say("%s%s%s%s%d / 끝 %d", wide(what, 40), wide(calls + "번", 8), wide(pg.rows("SELECT coalesce(sum(points), 0) FROM balance").get(0), 8),
                    wide(all(out, "isolation.level", "read_committed").size() + "건", 11), saved(group, topic, 0), end(topic, 0));
        }
    }
}
