package lab;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

/** 결제 회사가 보내는 알림(webhook)을 받는 우리 서버예요. */
@SpringBootApplication
@EnableScheduling
public class HookApp {
    public static void main(String[] args) { SpringApplication.run(HookApp.class, args); }
    static void say(String line) { System.out.println(LocalTime.now().toString().substring(0, 12) + "  " + line); }
}

/** 서명을 확인해요. 서명할 글 = 알림 번호 + "." + 보낸 시각 + "." + 본문 */
@Component
class Signature {
    final List<String> secrets; final Duration tolerance;
    Signature(@Value("${hook.secrets}") List<String> secrets, @Value("${hook.tolerance}") Duration tolerance) {
        this.secrets = secrets; this.tolerance = tolerance;
    }

    /** 문제가 없으면 null, 있으면 까닭이에요. 까닭은 우리 기록에만 남기고 상대에게는 알려 주지 않아요. */
    String problem(String id, long sentAt, String signatures, byte[] body) throws Exception {
        var gap = Duration.between(Instant.ofEpochSecond(sentAt), Instant.now()).abs();
        if (gap.compareTo(tolerance) > 0) return "시각이 " + gap.toMinutes() + "분 어긋남";
        for (String secret : secrets) {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(Base64.getDecoder().decode(secret.substring("whsec_".length())), "HmacSHA256"));
            mac.update((id + "." + sentAt + ".").getBytes(StandardCharsets.UTF_8));
            byte[] mine = ("v1," + Base64.getEncoder().encodeToString(mac.doFinal(body))).getBytes();
            for (String theirs : signatures.split(" "))
                if (MessageDigest.isEqual(mine, theirs.getBytes())) return null;      // 걸리는 시간이 일정한 비교
        }
        return "서명이 다름";
    }
}

record Order(long id, String state, int points) { }

@RestController
class Hook {
    final Signature signature; final Work work; final JdbcClient db; final ObjectMapper json;
    @Value("${lab.inbox}") boolean inbox;
    @Value("${lab.raw}") boolean raw;
    Hook(Signature signature, Work work, JdbcClient db, ObjectMapper json) { this.signature = signature; this.work = work; this.db = db; this.json = json; }

    @PostMapping("/hooks/payment")
    ResponseEntity<Void> got(@RequestHeader("webhook-id") String id, @RequestHeader("webhook-timestamp") long sentAt,
                             @RequestHeader("webhook-signature") String signatures, @RequestBody byte[] body) throws Exception {
        byte[] signed = raw ? body : json.writeValueAsBytes(json.readTree(body));
        String problem = signature.problem(id, sentAt, signatures, signed);
        if (problem != null) { HookApp.say(id + "  거절: " + problem); return ResponseEntity.status(401).build(); }
        if (!inbox) { Thread.sleep(3000); work.apply(id, new String(body, StandardCharsets.UTF_8)); return ResponseEntity.noContent().build(); }
        try {
            db.sql("INSERT INTO inbox (id, body) VALUES (?, ?)").params(id, new String(body, StandardCharsets.UTF_8)).update();
            HookApp.say(id + "  적어 둠");
        } catch (DuplicateKeyException again) { HookApp.say(id + "  이미 받은 알림"); }
        return ResponseEntity.noContent().build();                                    // 이미 받은 것도 잘 받았다고 답해요
    }

    @GetMapping("/orders/{id}")
    Order order(@PathVariable long id) { return db.sql("SELECT * FROM orders WHERE id = ?").param(id).query(Order.class).single(); }
}

/** 장부에서 하나씩 꺼내 일해요. */
@Service
class Work {
    final JdbcClient db; final ObjectMapper json; final TransactionTemplate together;
    final RestClient pay = RestClient.create("http://pay.example.net:9000");
    @Value("${lab.ask}") boolean ask;
    Work(JdbcClient db, ObjectMapper json, TransactionTemplate together) { this.db = db; this.json = json; this.together = together; }

    boolean next() {
        var row = db.sql("SELECT id, body FROM inbox WHERE done = FALSE ORDER BY got LIMIT 1").query().listOfRows();
        if (row.isEmpty()) return false;
        apply((String) row.getFirst().get("id"), (String) row.getFirst().get("body"));
        return true;
    }

    void apply(String id, String body) {
        var event = json.readTree(body);
        long order = event.at("/data/order").asLong();
        String told = event.get("type").asString().substring("payment.".length());
        String state = ask ? pay.get().uri("/payments/{id}", order).retrieve().body(Map.class).get("state").toString() : told;
        int points = told.equals("paid") && state.equals("paid") ? 100 : 0;
        together.executeWithoutResult(tx -> {          // 주문을 바꾸는 것과 "끝냄" 표시를 한 거래로. 중간에 죽으면 둘 다 없던 일이 돼요
            db.sql("UPDATE orders SET state = ?, points = points + ? WHERE id = ?").params(state, points, order).update();
            db.sql("UPDATE inbox SET done = TRUE WHERE id = ?").param(id).update();
        });
        HookApp.say(id + "  처리: 주문 " + order + "번은 " + state + (points > 0 ? ", 적립 +100" : ""));
    }
}

@Component
class Worker {
    final Work work;
    Worker(Work work) { this.work = work; }
    @Scheduled(fixedDelay = 100) void run() { while (work.next()) { } }
}
