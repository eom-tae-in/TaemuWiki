package bike;

import java.util.*;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** 빌리고 난 뒤의 일. 마일리지 쌓기, 휴대폰에 알리기, 지도 화면에 알리기를 저마다의 속도로 해요 */
@RestController @ConditionalOnProperty(name = "role", havingValue = "after")
class After {
    final JdbcClient db; final StringRedisTemplate redis; final JsonMapper json = new JsonMapper(); final RestClient fcm = RestClient.create("http://outside:9000"); @Value("${dedup}") boolean dedup; @Value("${area}") boolean area;
    After(JdbcClient db, StringRedisTemplate redis) { this.db = db; this.redis = redis; }

    @KafkaListener(topics = "rental", groupId = "mileage") @Transactional
    public void mileage(String body) {
        var e = json.readTree(body);
        if (!"paid".equals(e.get("type").asString())) return;
        App.nap("mileage");
        if (dedup && db.sql("INSERT IGNORE INTO done VALUES (?)").params("mileage-" + e.get("rental").asLong()).update() == 0) return;     // 이미 쌓은 대여예요
        db.sql("INSERT INTO mileage VALUES (?, 100) ON DUPLICATE KEY UPDATE points = points + 100").params(e.get("user").asString()).update();
    }
    @KafkaListener(topics = "rental", groupId = "push")
    public void push(String body) {
        var e = json.readTree(body);
        fcm.post().uri("/fcm/send?user={u}&type={t}", e.get("user").asString(), e.get("type").asString()).retrieve().toBodilessEntity();
    }
    @KafkaListener(topics = "rental", groupId = "live")
    public void live(String body) {
        if (!area) { redis.convertAndSend("live", body); return; }
        var e = json.readTree(body);
        if ("paid".equals(e.get("type").asString())) return;                    // 자전거 수가 안 바뀌는 일이에요
        int no = e.has("station") ? e.get("station").asInt() : db.sql("SELECT station FROM bikes WHERE id = ?").params(e.get("bike").asInt()).query(Integer.class).single();
        int left = db.sql("SELECT count(*) FROM bikes WHERE station = ? AND state = 'READY'").params(no).query(Integer.class).single();
        redis.convertAndSend("area:" + no % 60, "{\"station\":%d,\"bikes\":%d}".formatted(no, left));      // 대여소 3천 곳을 60칸으로 나눠요
    }

    @GetMapping("/mileage") List<Map<String, Object>> points() { return db.sql("SELECT * FROM mileage").query().listOfRows(); }
}
