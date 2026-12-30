package lab;

import java.net.URI;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** 상태 코드를 하나씩 만들어 보는 주소들이에요(12-04). */
@RestController
public class Codes {
    record Return(int rental, int distance) {}

    final Map<Integer, Instant> returned = new ConcurrentHashMap<>();

    /** 반납: 형식은 맞지만 값이 이상하면 422, 이미 반납했으면 409예요. */
    @PostMapping("/returns")
    ResponseEntity<?> giveBack(@RequestBody Return r) {
        if (r.distance() < 0) {
            var p = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, "distance는 0 이상이어야 해요");
            p.setProperty("field", "distance");
            return ResponseEntity.of(p).build();
        }
        Instant before = returned.putIfAbsent(r.rental(), Instant.now());
        if (before != null) {
            var p = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "대여 " + r.rental() + "번은 이미 반납했어요");
            p.setType(URI.create("https://api.example.com/problems/already-returned"));
            p.setTitle("이미 반납한 대여");
            p.setProperty("returnedAt", before.toString());
            return ResponseEntity.of(p).build();
        }
        return ResponseEntity.noContent().build();
    }

    /** 관리자 화면: 누구인지 모르면 401, 누구인지는 알지만 권한이 없으면 403이에요. 연습용이라 이름만 봐요. */
    @GetMapping("/admin")
    ResponseEntity<String> admin(@RequestHeader(value = "Authorization", required = false) String who) {
        if (who == null) return ResponseEntity.status(401).header("WWW-Authenticate", "Bearer realm=\"bikes\"").build();
        return who.equals("Bearer boss") ? ResponseEntity.ok("관리자 화면") : ResponseEntity.status(403).build();
    }

    @GetMapping("/boom")
    String boom() { throw new IllegalStateException("데이터베이스 비밀번호가 틀렸어요"); }

    @GetMapping("/late")
    String late(@RequestParam long ms) throws InterruptedException { Thread.sleep(ms); return "늦은 답\n"; }

    @GetMapping("/closed-today")
    ResponseEntity<String> closed() { return ResponseEntity.status(503).header("Retry-After", "30").body("점검 중\n"); }
}
