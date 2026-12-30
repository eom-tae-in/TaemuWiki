package lab;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

/** 결제 API 네 가지. 같은 요청이 두 번 왔을 때 돈이 몇 번 나가는지 견줘요. */
@SpringBootApplication
public class PayApp {
    public static void main(String[] args) { SpringApplication.run(PayApp.class, args); }
}

record Saved(String print, String state, Integer code, String body) { }

@RestController
class Pay {
    final JdbcClient db; final TransactionTemplate tx; final ObjectMapper json;
    @Value("${lab.work}") long work;
    @Value("${lab.takeover}") long takeover;
    Pay(JdbcClient db, TransactionTemplate tx, ObjectMapper json) { this.db = db; this.tx = tx; this.json = json; }

    // ---- 1. 아무것도 안 하기 ----
    @PostMapping("/plain") ResponseEntity<String> plain(@RequestBody String body) { return made(charge(body, "")); }

    // ---- 2. 먼저 찾아보고, 없으면 하기. 둘이 함께 찾으면 둘 다 없어요 ----
    @PostMapping("/look")
    ResponseEntity<String> look(@RequestHeader("Idempotency-Key") String key, @RequestBody String body, @RequestParam(defaultValue = "") String die) {
        var old = find("mina", key);
        if (old != null) return replay(old, print(body));
        String result = charge(body, die);
        db.sql("INSERT IGNORE INTO idem (user_id, k, print, state, code, body) VALUES ('mina', ?, ?, 'done', 201, ?)").params(key, print(body), result).update();
        return made(result);
    }

    // ---- 3. 열쇠를 먼저 넣고, 결제와 한 거래로 묶기 ----
    @PostMapping("/payments")
    ResponseEntity<String> pay(@RequestHeader(value = "Idempotency-Key", required = false) String key, @RequestHeader(value = "X-User", defaultValue = "mina") String user,
                               @RequestBody String body, @RequestParam(defaultValue = "") String die) {
        if (key == null) return problem(400, "Idempotency-Key 헤더가 필요해요");
        try {
            return tx.execute(t -> {
                db.sql("INSERT INTO idem (user_id, k, print, state) VALUES (?, ?, ?, 'running')").params(user, key, print(body)).update();
                String result = charge(body, die);
                db.sql("UPDATE idem SET state = 'done', code = 201, body = ? WHERE user_id = ? AND k = ?").params(result, user, key).update();
                return made(result);
            });
        } catch (DuplicateKeyException again) { return replay(find(user, key), print(body)); }
          catch (PessimisticLockingFailureException busy) { return problem(409, "같은 요청을 처리하고 있어요"); }
    }

    // ---- 4. 카드사처럼 바깥을 부를 때: 열쇠를 먼저 적어 두고, 바깥에도 같은 열쇠를 넘기기 ----
    @PostMapping("/card")
    ResponseEntity<String> card(@RequestHeader("Idempotency-Key") String key, @RequestBody String body, @RequestParam(defaultValue = "") String die) {
        try { db.sql("INSERT INTO idem (user_id, k, print, state) VALUES ('mina', ?, ?, 'running')").params(key, print(body)).update(); }
        catch (DuplicateKeyException again) {
            var old = find("mina", key);
            if (!old.print().equals(print(body)) || old.state().equals("done")) return replay(old, print(body));
            int mine = db.sql("UPDATE idem SET started = NOW(3) WHERE user_id = 'mina' AND k = ? AND state = 'running' AND started < NOW(3) - INTERVAL ? MICROSECOND").params(key, takeover * 1000).update();
            if (mine == 0) return problem(409, "같은 요청을 처리하고 있어요");             // 아직 살아 있어요. 이어받을 때가 아니에요
        }
        int amount = json.readTree(body).get("amount").asInt();
        rest(work);
        db.sql("INSERT IGNORE INTO card_company VALUES (?, ?)").params(key, amount).update();   // 카드사도 같은 열쇠는 한 번만
        if (die.equals("after")) Runtime.getRuntime().halt(1);
        String result = "{\"paid\":" + amount + "}";
        db.sql("UPDATE idem SET state = 'done', code = 201, body = ? WHERE user_id = 'mina' AND k = ?").params(result, key).update();
        return made(result);
    }

    @GetMapping("/count") String count() {
        return "우리 결제 " + db.sql("SELECT COUNT(*) FROM payments").query(Long.class).single() + "건, 카드사 " + db.sql("SELECT COUNT(*) FROM card_company").query(Long.class).single() + "건\n"; }
    @DeleteMapping("/count") void clear() { for (String t : List.of("payments", "idem", "card_company")) db.sql("DELETE FROM " + t).update(); }

    String charge(String body, String die) {
        var ask = json.readTree(body); var id = new GeneratedKeyHolder();
        rest(work);
        db.sql("INSERT INTO payments (order_id, amount) VALUES (?, ?)").params(ask.get("order").asInt(), ask.get("amount").asInt()).update(id);
        if (die.equals("after")) Runtime.getRuntime().halt(1);                              // 결제는 적었는데 답하기 전에 죽어요
        return "{\"payment\":" + id.getKey() + ",\"amount\":" + ask.get("amount").asInt() + "}";
    }
    Saved find(String user, String key) { return db.sql("SELECT print, state, code, body FROM idem WHERE user_id = ? AND k = ?").params(user, key).query(Saved.class).optional().orElse(null); }
    ResponseEntity<String> replay(Saved old, String print) {
        if (!old.print().equals(print)) return problem(422, "같은 열쇠로 다른 내용을 보냈어요");
        return ResponseEntity.status(old.code()).header("Idempotent-Replayed", "true").contentType(MediaType.APPLICATION_JSON).body(old.body());
    }
    static ResponseEntity<String> made(String body) { return ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON).body(body); }
    static ResponseEntity<String> problem(int code, String why) { return ResponseEntity.status(code).contentType(MediaType.APPLICATION_PROBLEM_JSON).body("{\"status\":" + code + ",\"title\":\"" + why + "\"}"); }
    static String print(String body) { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8))); } catch (Exception e) { throw new IllegalStateException(e); } }
    static void rest(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
}
