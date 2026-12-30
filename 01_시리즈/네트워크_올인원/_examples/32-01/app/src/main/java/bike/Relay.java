package bike;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 0.2초마다 outbox에 적힌 일을 순서대로 Kafka에 보내요. Kafka가 멈춰 있으면 그대로 쌓여 있어요 */
@Component @ConditionalOnProperty(name = "role", havingValue = "rental")
class Relay {
    record Row(long id, String topic, String k, String body) {}
    final JdbcClient db; final KafkaTemplate<String, String> kafka; final TransactionTemplate tx; @Value("${relay.one-by-one}") boolean oneByOne;
    Relay(JdbcClient db, KafkaTemplate<String, String> kafka, PlatformTransactionManager m, @Value("${relay.isolation}") String level) {
        this.db = db; this.kafka = kafka; tx = new TransactionTemplate(m); tx.setIsolationLevelName(level);
    }

    @Scheduled(fixedDelay = 200)
    public void run() {
        tx.executeWithoutResult(t -> {
            var rows = db.sql("SELECT id, topic, k, body FROM outbox WHERE sent IS NULL ORDER BY id LIMIT 200 FOR UPDATE SKIP LOCKED").query(Row.class).list();
            if (rows.isEmpty()) return;
            var sends = rows.stream().map(r -> { var f = kafka.send(r.topic(), r.k(), r.body()); if (oneByOne) f.join(); return f; }).toList();
            sends.forEach(f -> f.join());                                // 모두 받았다는 답까지 기다려요
            db.sql("UPDATE outbox SET sent = now(3) WHERE id IN (:ids)").param("ids", rows.stream().map(Row::id).toList()).update();
        });
    }
}
