package lab;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.accept.*;
import org.springframework.web.bind.annotation.*;

/** 목록을 나눠 주는 두 가지 방법과, 판이 둘인 API예요. */
@SpringBootApplication
public class ShopApp {
    public static void main(String[] args) { SpringApplication.run(ShopApp.class, args); }

    /** 1판을 부른 답에 "언제부터 옛것이고, 언제 없어지는지"를 헤더로 붙여요. */
    @Bean ApiVersionDeprecationHandler oldVersions() {
        var h = new StandardApiVersionDeprecationHandler();
        h.configureVersion("1").setDeprecationDate(ZonedDateTime.parse("2026-12-01T00:00:00Z")).setSunsetDate(ZonedDateTime.parse("2027-06-30T00:00:00Z"));
        return h;
    }
}

record Rental(long id, LocalDateTime startedAt, int minutes) { }

@RestController
class Rentals {
    final JdbcClient db;
    Rentals(JdbcClient db) { this.db = db; }

    /** 쪽 번호로: 앞의 것을 세어 건너뛰어요. */
    @GetMapping(value = "/rentals", params = "page")
    List<Rental> page(@RequestParam int page) {
        return db.sql("SELECT id, started_at, minutes FROM rentals ORDER BY started_at DESC, id DESC LIMIT 20 OFFSET ?").param((page - 1) * 20).query(Rental.class).list();
    }

    /** 이어 읽기: 마지막에 본 것의 다음부터 찾아요. */
    @GetMapping(value = "/rentals", params = "!page")
    ResponseEntity<List<Rental>> after(@RequestParam(required = false) String after) {
        List<Rental> rows;
        if (after == null) rows = db.sql("SELECT id, started_at, minutes FROM rentals ORDER BY started_at DESC, id DESC LIMIT 20").query(Rental.class).list();
        else {
            String[] at = new String(Base64.getUrlDecoder().decode(after), StandardCharsets.UTF_8).split("_");
            // (started_at, id) < (?, ?)와 같은 뜻이에요. MySQL은 이렇게 풀어 써야 색인에서 바로 그 자리로 가요
            rows = db.sql("SELECT id, started_at, minutes FROM rentals WHERE started_at <= :at AND (started_at < :at OR id < :id) ORDER BY started_at DESC, id DESC LIMIT 20")
                .param("at", LocalDateTime.parse(at[0])).param("id", Long.parseLong(at[1])).query(Rental.class).list();
        }
        var ok = ResponseEntity.ok();
        if (rows.size() == 20) {
            var last = rows.getLast();
            String next = Base64.getUrlEncoder().withoutPadding().encodeToString((last.startedAt() + "_" + last.id()).getBytes(StandardCharsets.UTF_8));
            ok.header("Link", "</rentals?after=" + next + ">; rel=\"next\"");
        }
        return ok.body(rows);
    }

    /** 실습용: 새 대여를 더하거나, 가장 새것을 지워요. */
    @PostMapping("/rentals/new") void add(@RequestParam int n) {
        for (int i = 0; i < n; i++) db.sql("INSERT INTO rentals (user_id, bike_id, started_at, minutes) VALUES (1, 1, '2026-12-24 12:00:00', 9)").update();
    }
    @DeleteMapping("/rentals/new") void remove(@RequestParam int n) { db.sql("DELETE FROM rentals ORDER BY started_at DESC, id DESC LIMIT ?").param(n).update(); }

    // ---- 판이 둘인 API ----
    @GetMapping(value = "/bikes/{id}", version = "1") Map<String, Object> v1(@PathVariable long id) { return Map.of("id", id, "place", "마포 3번 거치대"); }
    @GetMapping(value = "/bikes/{id}", version = "2") Map<String, Object> v2(@PathVariable long id) { return Map.of("id", id, "place", Map.of("area", "마포", "dock", 3)); }
}
