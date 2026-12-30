package lab;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 0.2초마다 outbox에서 안 보낸 것을 순서대로 꺼내 Kafka에 보내고, 보냈다고 적어요 */
@Component @ConditionalOnExpression("'${role}' == 'rental' and ${relay.send}")
class Relay {
    record Row(long id, String topic, String k, String body) {}
    final JdbcClient db; final KafkaTemplate<String, String> kafka; @Value("${relay.die}") boolean die;
    Relay(JdbcClient db, KafkaTemplate<String, String> kafka) { this.db = db; this.kafka = kafka; }

    @Scheduled(fixedDelay = 200) @Transactional
    void run() throws Exception {
        for (Row r : db.sql("SELECT id, topic, k, body FROM outbox WHERE sent_at IS NULL ORDER BY id LIMIT 100 FOR UPDATE").query(Row.class).list()) {
            kafka.send(r.topic(), r.k(), r.body()).get();                 // Kafka가 받았다고 할 때까지 기다려요
            if (die) App.die("Kafka에 보낸 뒤, 보냈다고 적기 전");
            db.sql("UPDATE outbox SET sent_at = now(3) WHERE id = ?").params(r.id()).update();
        }
    }
}
