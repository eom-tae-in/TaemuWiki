package lab;

import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** 대여 번호마다 한 번만 결제해요 */
@RestController @ConditionalOnProperty(name = "role", havingValue = "pay")
class Pay {
    final JdbcClient db; Pay(JdbcClient db) { this.db = db; }

    @PutMapping("/payments/{rental}") @Transactional
    public ResponseEntity<String> pay(@PathVariable int rental, @RequestParam String user, @RequestParam int won) {
        if (db.sql("INSERT IGNORE INTO payments VALUES (?, ?, ?, '결제')").params(rental, user, won).update() == 0) return ResponseEntity.ok("이미 결제함");
        if (db.sql("UPDATE wallets SET won = won - ? WHERE user = ? AND won >= ?").params(won, user, won).update() == 1) return ResponseEntity.ok("결제함");
        db.sql("DELETE FROM payments WHERE rental = ?").params(rental).update(); return ResponseEntity.status(402).body("잔액이 모자람");
    }
    @GetMapping("/wallets") List<Map<String, Object>> wallets() { return db.sql("SELECT * FROM wallets").query().listOfRows(); }
}
