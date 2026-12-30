package lab;

import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

/** 자전거를 대여 번호로 잡아요. 같은 번호로 두 번 잡아도, 두 번 놓아도 결과가 같아요 */
@RestController @ConditionalOnProperty(name = "role", havingValue = "bike")
class Bike {
    final JdbcClient db; Bike(JdbcClient db) { this.db = db; }

    @PutMapping("/holds/{rental}") ResponseEntity<String> hold(@PathVariable int rental, @RequestParam int bike) {
        db.sql("UPDATE bikes SET held_by = ? WHERE id = ? AND held_by IS NULL").params(rental, bike).update();
        Integer by = db.sql("SELECT held_by FROM bikes WHERE id = ?").params(bike).query(Integer.class).single();
        return by == rental ? ResponseEntity.ok("잡음") : ResponseEntity.status(409).body("다른 대여가 잡음");
    }
    @DeleteMapping("/holds/{rental}") String free(@PathVariable int rental) {
        db.sql("UPDATE bikes SET held_by = NULL WHERE held_by = ?").params(rental).update(); return "놓음";
    }
    @GetMapping("/bikes") List<Map<String, Object>> bikes() { return db.sql("SELECT * FROM bikes").query().listOfRows(); }
}
