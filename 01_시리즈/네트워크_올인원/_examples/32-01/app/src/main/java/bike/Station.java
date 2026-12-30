package bike;

import io.github.resilience4j.circuitbreaker.*;
import java.time.Duration;
import java.util.concurrent.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

/** 대여소 보기. Redis에 있으면 그것을, 없으면 DB에서 읽어 잠깐 담아 둬요. 어디서 왔는지는 X-From에 적어요 */
@RestController @ConditionalOnProperty(name = "role", havingValue = "station")
class Station {
    record Found(String body, String from) {}
    final JdbcClient db; final StringRedisTemplate redis; final ConcurrentMap<Integer, CompletableFuture<Found>> going = new ConcurrentHashMap<>();
    @Value("${station.ttl}") int ttl; @Value("${station.one-reader}") boolean oneReader;
    final Soon soon; final CircuitBreaker breaker;
    Station(JdbcClient db, StringRedisTemplate redis, Soon soon, @Value("${station.breaker}") boolean cut) {
        this.db = db; this.redis = redis; this.soon = soon;
        breaker = cut ? CircuitBreaker.of("redis", CircuitBreakerConfig.custom().slidingWindowSize(20).minimumNumberOfCalls(10)
            .failureRateThreshold(50).waitDurationInOpenState(Duration.ofSeconds(5)).permittedNumberOfCallsInHalfOpenState(3).build()) : null;
    }
    /** Redis에서 읽어요. 차단기가 있으면, 계속 실패할 때 5초 동안 묻지 않고 바로 예외를 내요 */
    String cached(int id) { return breaker == null ? redis.opsForValue().get("station:" + id) : breaker.executeSupplier(() -> redis.opsForValue().get("station:" + id)); }

    @GetMapping("/stations/{id}") ResponseEntity<String> one(@PathVariable int id) {
        String body = null; boolean works = ttl > 0;
        if (works) try { body = cached(id); } catch (RuntimeException e) { works = false; }
        var found = body != null ? new Found(body, "redis") : oneReader ? together(id, works) : load(id, works);
        if (found.body() == null) return ResponseEntity.notFound().build();
        var bikes = soon.of(id);                                                 // 30분 뒤의 예상. 없으면 그 칸을 빼고 보여 줘요
        body = bikes == null ? found.body() : found.body().replace("}", ",\"soon\":" + bikes + "}");
        return ResponseEntity.ok().header("Content-Type", "application/json").header("X-From", found.from()).body(body);
    }

    /** 자전거 하나 보기. Redis, DB, 예측 서버를 차례로 지나요. 예측이 없으면 그 칸을 빼요 */
    @GetMapping("/bikes/{id}") ResponseEntity<?> bike(@PathVariable int id) {
        var body = redis.opsForValue().get("bike:" + id); var from = body != null ? "redis" : "db";
        if (body == null) {
            var b = db.sql("SELECT station, state FROM bikes WHERE id = ?").params(id).query().listOfRows();
            if (b.isEmpty()) return ResponseEntity.notFound().build();
            var soon = this.soon.of((Integer) b.getFirst().get("station"));
            body = "{\"id\":%d,\"station\":%s,\"state\":\"%s\"%s}".formatted(id, b.getFirst().get("station"), b.getFirst().get("state"), soon == null ? "" : ",\"soon\":" + soon);
            redis.opsForValue().set("bike:" + id, body, Duration.ofSeconds(ttl));
        }
        return ResponseEntity.ok().header("Content-Type", "application/json").header("X-From", from).body(body);
    }

    /** DB에서 읽어 Redis에 담아요. Redis가 고장이면 담지 않아요 */
    Found load(int id, boolean works) {
        App.nap("db");
        var s = db.sql("SELECT s.name, (SELECT count(*) FROM bikes b WHERE b.station = s.id AND b.state = 'READY') AS bikes FROM stations s WHERE s.id = ?").params(id).query().listOfRows();
        if (s.isEmpty()) return new Found(null, "db");
        var body = "{\"id\":%d,\"name\":\"%s\",\"bikes\":%s}".formatted(id, s.getFirst().get("name"), s.getFirst().get("bikes"));
        if (works) try { redis.opsForValue().set("station:" + id, body, Duration.ofSeconds(ttl)); } catch (RuntimeException e) { works = false; }
        return new Found(body, works || ttl == 0 ? "db" : "db-only");
    }

    /** 같은 대여소를 여럿이 한꺼번에 찾으면 먼저 온 한 명만 DB에 가고, 나머지는 그 답을 함께 받아요 */
    Found together(int id, boolean works) {
        var mine = new CompletableFuture<Found>(); var first = going.putIfAbsent(id, mine);
        if (first != null) return new Found(first.join().body(), "wait");
        try { var f = load(id, works); mine.complete(f); return f; }
        catch (RuntimeException e) { mine.completeExceptionally(e); throw e; }
        finally { going.remove(id); }
    }
}
