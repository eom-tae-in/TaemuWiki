package lab;

import java.util.List;
import java.util.Map;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** "대여됨"을 받을 때마다 100점을 쌓아요 */
@RestController @ConditionalOnProperty(name = "role", havingValue = "point")
class Point {
    final JdbcClient db; @Value("${dedupe}") boolean dedupe;
    Point(JdbcClient db) { this.db = db; }

    @KafkaListener(topics = "rented") @Transactional
    void rented(String event) {
        LoggerFactory.getLogger("lab.point").info("받음 {}", event);
        if (dedupe && db.sql("INSERT IGNORE INTO done VALUES (?)").params(event).update() == 0) return;   // 이미 한 일
        db.sql("INSERT INTO points VALUES ('mina', 100) ON DUPLICATE KEY UPDATE total = total + 100").update();
    }
    @GetMapping("/points") List<Map<String, Object>> points() { return db.sql("SELECT * FROM points").query().listOfRows(); }
}
