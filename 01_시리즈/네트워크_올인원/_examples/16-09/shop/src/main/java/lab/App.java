package lab;

import com.github.benmanes.caffeine.cache.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** 가격을 앱 메모리(2초), Redis(4초), 데이터베이스 차례로 찾아요. 어디서 찾았는지 본문에 적어요. */
@SpringBootApplication
@RestController
public class App {
    static final HttpClient DB = HttpClient.newHttpClient();              // 데이터베이스 자리의 서버. 30ms 걸려요
    final Cache<String, String> memory = Caffeine.newBuilder().expireAfterWrite(Duration.ofSeconds(2)).build();
    final StringRedisTemplate redis;
    App(StringRedisTemplate redis) { this.redis = redis; }
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @GetMapping("/{door}/price/{id}") ResponseEntity<String> price(@PathVariable String id) throws Exception {
        long start = System.nanoTime(); String from = "앱 메모리", v = memory.getIfPresent(id);
        if (v == null) { from = "Redis"; v = redis.opsForValue().get("price:" + id); }
        if (v == null) {
            from = "데이터베이스";
            v = DB.send(HttpRequest.newBuilder(URI.create("http://172.28.70.30:8080/db?ms=30")).build(), HttpResponse.BodyHandlers.ofString()).body().split(",")[0];
            redis.opsForValue().set("price:" + id, v, Duration.ofSeconds(4));
        }
        if (!from.equals("앱 메모리")) memory.put(id, v);
        String took = String.format("%.3fms", (System.nanoTime() - start) / 1e6);          // 앱 안에서 찾는 데 걸린 시간
        return ResponseEntity.ok().header("Cache-Control", "max-age=2, s-maxage=2").header("X-App", System.getenv("NAME")).body(v + "  " + from + "  " + took + "\n");
    }

    /** 안쪽부터 비워요: Redis를 지우고, 모든 앱에 "메모리도 비워요"라고 알려요. */
    @PostMapping("/evict/{id}") void evict(@PathVariable String id, @RequestParam(defaultValue = "true") boolean tell) {
        redis.delete("price:" + id); memory.invalidate(id);
        if (tell) redis.convertAndSend("evict", id);
    }

    @Bean RedisMessageListenerContainer listen(RedisConnectionFactory f) {
        var c = new RedisMessageListenerContainer(); c.setConnectionFactory(f);
        c.addMessageListener((m, p) -> memory.invalidate(new String(m.getBody())), ChannelTopic.of("evict"));
        return c;
    }
}
