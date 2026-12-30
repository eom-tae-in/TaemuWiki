package bike;

import java.util.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.*;
import org.springframework.web.bind.annotation.*;

/** 빌리기와 반납. DB의 일은 짧게 끝내고, 바깥을 부르는 일은 그 밖에서 해요 */
@RestController @ConditionalOnProperty(name = "role", havingValue = "rental")
class Rental {
    @FeignClient(name = "city", url = "${city.url}") interface City { @PostMapping("/city/approve") Map<String, Object> approve(@RequestParam("bike") int bike, @RequestParam("user") String user); }
    @FeignClient(name = "pay", url = "${pay.url}") interface Pay {
        @PostMapping("/pay/charges") Map<String, Object> charge(@RequestHeader("Idempotency-Key") String key, @RequestParam("won") int won);
        @GetMapping("/pay/charges/{key}") Map<String, Object> look(@PathVariable("key") String key);
    }
    static final Logger log = LoggerFactory.getLogger("ride");
    final JdbcClient db; final TransactionTemplate tx; final City city; final Pay pay; final Town town; final KafkaTemplate<String, String> kafka; @Value("${city.ask}") boolean ask; @Value("${rental.careless}") boolean careless; @Value("${pay.when}") String when; @Value("${events}") String events;
    Rental(JdbcClient db, TransactionTemplate tx, City city, Pay pay, Town town, KafkaTemplate<String, String> kafka) { this.db = db; this.tx = tx; this.city = city; this.pay = pay; this.town = town; this.kafka = kafka; }

    /** 알릴 일을 같은 트랜잭션에 적어요. direct는 커밋한 뒤 Kafka에 바로 보내서, 사이에서 멈추면 사라지는 잘못된 방법이에요 */
    void tell(String topic, String key, String body) {
        if (events.equals("direct")) { TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() { @Override public void afterCommit() { Thread.startVirtualThread(() -> kafka.send(topic, key, body)); } }); return; }
        db.sql("INSERT INTO outbox (topic, k, body) VALUES (?, ?, ?)").params(topic, key, body).update();
    }

    /** 빌리기: 지자체에 묻고(동기), 자전거를 잡고, 알릴 일을 함께 적어요 */
    @PostMapping("/rentals") ResponseEntity<?> rent(@RequestHeader("X-User") String user, @RequestHeader("Idempotency-Key") String key, @RequestParam int bike) {
        var before = db.sql("SELECT id, bike, state FROM rentals WHERE k = ?").params(key).query().listOfRows();
        if (!before.isEmpty()) return ResponseEntity.ok(before.getFirst());                       // 같은 요청이 또 온 거예요
        String where = "city" + bike % 10;                                                       // 자전거 번호의 끝자리를 도시로 쳐요
        if (ask) try { town.ask(where, () -> city.approve(bike, user)); }
        catch (RuntimeException e) {
            if (!town.guarded()) throw e;
            return ResponseEntity.status(503).header("Retry-After", "10").body(Map.of("error", where + "가 답하지 않아요", "why", e.getClass().getSimpleName()));
        }
        try {
            var id = tx.execute(t -> {
                if (!take(bike)) return null;
                var made = new GeneratedKeyHolder();
                db.sql("INSERT INTO rentals (k, user, bike, state) VALUES (?, ?, ?, 'RIDING')").params(key, user, bike).update(made);
                tell("rental", user, "{\"type\":\"rented\",\"rental\":%s,\"user\":\"%s\",\"bike\":%d}".formatted(made.getKey(), user, bike));
                return made.getKey();
            });
            if (id == null) return ResponseEntity.status(409).body(Map.of("error", "이미 누가 타고 있어요"));
            return ResponseEntity.status(201).body(Map.of("id", id, "bike", bike, "state", "RIDING"));
        } catch (DuplicateKeyException e) { return ResponseEntity.ok(db.sql("SELECT id, bike, state FROM rentals WHERE k = ?").params(key).query().singleRow()); }
    }

    /** 자전거 잡기. 조건을 UPDATE 안에 넣어서 확인과 바꾸기가 한 번에 일어나요. careless는 확인을 따로 하면 무슨 일이 나는지 보여 주는 잘못된 방법이에요 */
    boolean take(int bike) {
        if (!careless) return db.sql("UPDATE bikes SET state = 'RIDING' WHERE id = ? AND state = 'READY'").params(bike).update() == 1;
        if (!"READY".equals(db.sql("SELECT state FROM bikes WHERE id = ?").params(bike).query(String.class).single())) return false;
        App.nap("gap");
        return db.sql("UPDATE bikes SET state = 'RIDING' WHERE id = ?").params(bike).update() >= 0;
    }

    /** 반납: 자전거를 돌려놓고 '결제 중'으로 적은 뒤에, DB를 놓고 결제 회사를 불러요 */
    @PostMapping("/rentals/{id}/return") ResponseEntity<?> back(@RequestHeader("X-User") String user, @PathVariable long id, @RequestParam int station, @RequestParam(defaultValue = "20") int minutes) {
        int won = 1000 + Math.max(0, (minutes - 60 + 4) / 5) * 200;                              // 1시간 1,000원, 그 뒤 5분마다 200원(예시)
        tx.executeWithoutResult(t -> {
            if (db.sql("UPDATE rentals SET state = 'PAYING', won = ?, ended = now(3) WHERE id = ? AND user = ? AND state = 'RIDING'").params(won, id, user).update() == 0) return;
            db.sql("UPDATE bikes SET state = 'READY', station = ? WHERE id = (SELECT bike FROM rentals WHERE id = ?)").params(station, id).update();
            tell("rental", user, "{\"type\":\"returned\",\"rental\":%d,\"user\":\"%s\",\"station\":%d}".formatted(id, user, station));
            if (when.equals("inside")) settle(id);                 // 잘못된 방법: DB 연결을 쥔 채로 결제 회사를 기다려요
        });
        if (when.equals("later")) { Thread.startVirtualThread(() -> settle(id)); return ResponseEntity.ok(Map.of("id", id, "won", won, "state", "PAYING")); }      // 기다리지 않고 답해요
        return ResponseEntity.ok(settle(id));
    }

    /** 결제하고 결과를 적어요. 답을 못 받으면 '결제 중'으로 남겨요 */
    Map<String, Object> settle(long id) {
        var r = db.sql("SELECT id, user, won, state FROM rentals WHERE id = ?").params(id).query().singleRow();
        if (!"PAYING".equals(r.get("state"))) return r;
        try {
            pay.charge("rental-" + id, (Integer) r.get("won"));
            done(id, (String) r.get("user"), (Integer) r.get("won"));
        } catch (RuntimeException e) { log.warn("결제 {} 모름: {}", id, e.getClass().getSimpleName()); }
        return db.sql("SELECT id, won, state FROM rentals WHERE id = ?").params(id).query().singleRow();
    }
    void done(long id, String user, int won) {
        tx.executeWithoutResult(t -> { if (db.sql("UPDATE rentals SET state = 'PAID' WHERE id = ? AND state = 'PAYING'").params(id).update() == 1) tell("rental", user, "{\"type\":\"paid\",\"rental\":%d,\"user\":\"%s\",\"won\":%d}".formatted(id, user, won)); });
    }

    /** '결제 중'으로 남은 것을 결제 회사에 물어 맞춰요. 결제가 됐으면 됐다고 적고, 없으면 같은 번호로 다시 청구해요 */
    @PostMapping("/rentals/reconcile") Map<String, Object> reconcile() {
        int was = 0, again = 0;
        for (var r : db.sql("SELECT id, user, won FROM rentals WHERE state = 'PAYING' AND ended < now(3) - INTERVAL 3 SECOND").query().listOfRows()) {
            long id = ((Number) r.get("id")).longValue();
            if (Boolean.TRUE.equals(pay.look("rental-" + id).get("paid"))) { done(id, (String) r.get("user"), (Integer) r.get("won")); was++; } else { settle(id); again++; }
        }
        return Map.of("이미 결제됨", was, "다시 청구", again);
    }
    @GetMapping("/rentals/count") List<Map<String, Object>> count() { return db.sql("SELECT state, count(*) AS n FROM rentals GROUP BY state").query().listOfRows(); }
}
