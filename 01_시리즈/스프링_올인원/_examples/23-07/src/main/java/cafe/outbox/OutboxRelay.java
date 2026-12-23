package cafe.outbox;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 편지함을 읽어 카프카로 보내는 배달부. 여러 대가 떠도 한 번에 한 명만 일해요. */
@Component
public class OutboxRelay {
    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH = 500;
    private static final long LOCK = 2306;
    private final JdbcClient jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transaction;

    public OutboxRelay(JdbcClient jdbc, KafkaTemplate<String, String> kafka, TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.transaction = transaction;
    }

    @Scheduled(fixedDelayString = "${cafe.outbox.interval}")
    public void relay() {
        while (transaction.execute(status -> sendWaiting()) == BATCH) {
            log.debug("편지가 더 있어요");
        }
    }

    private int sendWaiting() {
        if (!jdbc.sql("select pg_try_advisory_xact_lock(?)").param(LOCK).query(Boolean.class).single()) {
            return 0;                                                     // 다른 서버가 배달 중이에요
        }
        List<Letter> letters = jdbc.sql("""
                select id, topic, msg_key, payload, traceparent from outbox
                where sent_at is null order by id limit ?""").param(BATCH).query(Letter.class).list();
        if (letters.isEmpty()) {
            return 0;
        }
        CompletableFuture.allOf(letters.stream().map(l -> kafka.send(l.toRecord()))
                .toArray(CompletableFuture[]::new)).join();               // 모두 도착한 걸 확인하고
        jdbc.sql("update outbox set sent_at = now() where id in (:ids)")  // 그다음에 표시해요
                .param("ids", letters.stream().map(Letter::id).toList()).update();
        return letters.size();
    }

    @Scheduled(cron = "0 30 4 * * *", zone = "Asia/Seoul")
    public void clean() {
        jdbc.sql("delete from outbox where sent_at < now() - interval '7 days'").update();
    }

    record Letter(long id, String topic, String msgKey, String payload, String traceparent) {
        ProducerRecord<String, String> toRecord() {
            var record = new ProducerRecord<>(topic, msgKey, payload);
            if (traceparent != null) {
                record.headers().add(TraceParent.HEADER, traceparent.getBytes(StandardCharsets.UTF_8));
            }
            return record;
        }
    }
}
