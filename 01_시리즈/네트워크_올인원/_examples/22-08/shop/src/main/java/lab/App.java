package lab;

import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@SpringBootApplication
public class App {
    public static void main(String[] a) { SpringApplication.run(App.class, a); }
}

/** 적립 서비스(point 상자)를 부르는 곳. 보호 장치만 다르고 하는 일은 같아요 */
@Service
class Point {
    final RestClient http; final AtomicInteger calls = new AtomicInteger();
    Point(RestClient.Builder b) { http = b.baseUrl("http://point:8080").build(); }

    String call() { calls.incrementAndGet(); return http.get().uri("/").retrieve().body(String.class).strip(); }

    int calls() { return calls.getAndSet(0); }        // 지난번에 물은 뒤로 적립 서비스를 부른 수
    String plain() { return call(); }

    @CircuitBreaker(name = "point", fallbackMethod = "later")
    String breaker() { return call(); }

    @Bulkhead(name = "point", fallbackMethod = "later")
    String bulkhead() { return call(); }

    @Retry(name = "point") @CircuitBreaker(name = "point")
    String both() { return call(); }

    String later(Throwable t) {                      // 대신할 답. 원래 메서드와 인자와 답의 모양이 같고 끝에 예외를 받아요
        return t instanceof CallNotPermittedException ? "나중에 적립(안 부름)" : "나중에 적립(" + t.getClass().getSimpleName() + ")";
    }
}

@RestController
class Web {
    final Point point;
    Web(Point point, CircuitBreakerRegistry breakers) {
        this.point = point; long t0 = System.currentTimeMillis();
        breakers.circuitBreaker("point").getEventPublisher().onStateTransition(e ->
            System.out.printf("차단기 %.1f초 %s%n", (System.currentTimeMillis() - t0) / 1000.0, e.getStateTransition()));
    }
    @GetMapping("/plain") String plain() { return point.plain(); }
    @GetMapping("/breaker") String breaker() { return point.breaker(); }
    @GetMapping("/bulkhead") String bulkhead() { return point.bulkhead(); }
    @GetMapping("/both") String both() { return point.both(); }
    @GetMapping("/bikes") String bikes() { return "자전거 목록"; }        // 마일리지와 상관없는 화면
    @GetMapping("/calls") int calls() { return point.calls(); }

    @ExceptionHandler ResponseEntity<String> fail(Exception e) { return ResponseEntity.status(503).body(e.getClass().getSimpleName()); }
}
