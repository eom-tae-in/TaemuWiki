package lab;

import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

/** 대여를 적고 "대여됨"을 Kafka에 알리는 세 방법 */
@RestController @ConditionalOnProperty(name = "role", havingValue = "rental")
class Rental {
    final JdbcClient db; final TransactionTemplate tx; final KafkaTemplate<String, String> kafka;
    Rental(JdbcClient db, TransactionTemplate tx, KafkaTemplate<String, String> kafka) { this.db = db; this.tx = tx; this.kafka = kafka; }

    void save(int id) { db.sql("INSERT INTO rentals VALUES (?, 7, 'mina')").params(id).update(); }
    void send(int id) throws Exception { kafka.send("rented", "mina", "rental-" + id).get(); }

    /** DB에 적고 나서 보내요. 그 사이에 죽으면 알림이 없어요 */
    @PostMapping("/db-first/{id}") String dbFirst(@PathVariable int id, @RequestParam(defaultValue = "false") boolean die) throws Exception {
        tx.executeWithoutResult(t -> save(id)); if (die) App.die("DB에 적은 뒤, 보내기 전"); send(id); return "대여 " + id;
    }
    /** 보내고 나서 DB에 적어요. DB가 거절하면 없는 대여를 알린 셈이에요 */
    @PostMapping("/kafka-first/{id}") String kafkaFirst(@PathVariable int id, @RequestParam(defaultValue = "false") boolean fail) throws Exception {
        send(id); tx.executeWithoutResult(t -> { save(id); if (fail) throw new IllegalStateException("DB가 거절"); }); return "대여 " + id;
    }
    /** 보낼 것을 같은 DB의 표(outbox)에 함께 적어요. 보내기는 Relay가 해요 */
    @PostMapping("/outbox/{id}") String outbox(@PathVariable int id, @RequestParam(defaultValue = "false") boolean die) {
        tx.executeWithoutResult(t -> {
            save(id);
            db.sql("INSERT INTO outbox (topic, k, body) VALUES ('rented', 'mina', ?)").params("rental-" + id).update();
        });
        if (die) App.die("DB에 적은 뒤, 보내기 전"); return "대여 " + id;
    }
    @GetMapping("/unsent") Map<String, Object> unsent() { return db.sql("SELECT count(*) unsent FROM outbox WHERE sent_at IS NULL").query().singleRow(); }
}
