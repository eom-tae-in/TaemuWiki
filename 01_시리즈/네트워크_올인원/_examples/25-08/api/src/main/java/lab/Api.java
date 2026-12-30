package lab;

import java.time.Duration;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;

/** 자전거 대여 앱이에요. 조회는 Redis를 먼저 보고 없으면 MariaDB에서, 대여는 MariaDB에 적고 Kafka에 알려요. */
@SpringBootApplication
@RestController
public class Api {
    final JdbcTemplate db; final StringRedisTemplate redis; final KafkaTemplate<String, String> kafka;
    Api(JdbcTemplate db, StringRedisTemplate redis, KafkaTemplate<String, String> kafka) { this.db = db; this.redis = redis; this.kafka = kafka; }

    @GetMapping("/bikes/{id}")
    Map<String, String> bike(@PathVariable String id) {
        String state = redis.opsForValue().get("bike:" + id);
        if (state != null) return Map.of("bike", id, "state", state, "from", "redis");
        state = db.queryForObject("select state from bikes where id = ?", String.class, id);
        redis.opsForValue().set("bike:" + id, state, Duration.ofSeconds(60));
        return Map.of("bike", id, "state", state, "from", "mariadb");
    }

    @PostMapping("/bikes/{id}/rent")
    Map<String, String> rent(@PathVariable String id) throws Exception {
        db.update("update bikes set state = 'rented' where id = ?", id);
        redis.delete("bike:" + id);
        var sent = kafka.send("rentals", id, "rented").get().getRecordMetadata();
        return Map.of("bike", id, "state", "rented", "kafka", sent.topic() + "-" + sent.partition() + "@" + sent.offset());
    }

    @KafkaListener(topics = "rentals", groupId = "points")
    void read(String text) { System.out.println("포인트 적립: " + text); }

    static void main(String[] args) { SpringApplication.run(Api.class, args); }
}
