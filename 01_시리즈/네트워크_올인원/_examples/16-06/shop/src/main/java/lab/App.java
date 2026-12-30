package lab;

import com.github.benmanes.caffeine.cache.*;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

/** 같은 조회를 100명이 한꺼번에 부를 때, 데이터베이스가 몇 번 일하는지 세요. */
@SpringBootApplication
@EnableCaching
@RestController
public class App {
    final Bikes bikes; App(Bikes bikes) { this.bikes = bikes; }
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @GetMapping("/") String up() { return "ok"; }
    @GetMapping("/plain/{id}") String plain(@PathVariable long id) { return bikes.plain(id); }
    @GetMapping("/sync/{id}") String sync(@PathVariable long id) { return bikes.sync(id); }
    @GetMapping("/refresh/{id}") String refresh(@PathVariable long id) { return bikes.refresh(id); }
    @GetMapping("/__count") String count() { return "" + bikes.count(); }
}

@Service
class Bikes {
    private final AtomicInteger asked = new AtomicInteger();
    private final Semaphore pool = new Semaphore(10);                                       // 데이터베이스 연결 10개
    /** 1초가 지난 것을 누가 부르면 옛 값을 바로 주고, 뒤에서 한 번만 새로 읽어요. 1분이 지나면 버려요. */
    private final LoadingCache<Long, String> early = Caffeine.newBuilder().maximumSize(1000)
        .refreshAfterWrite(Duration.ofSeconds(1)).expireAfterWrite(Duration.ofMinutes(1)).build(this::read);

    @Cacheable("plain") public String plain(long id) { return read(id); }
    @Cacheable(cacheNames = "sync", sync = true) public String sync(long id) { return read(id); }

    public String refresh(long id) { return early.get(id); }
    public int count() { return asked.getAndSet(0); }                               // 필드를 바로 보면 스프링이 만든 대리 객체의 빈 필드라 null이에요

    String read(long id) {                                                          // 200ms 걸리는 조회의 흉내
        asked.incrementAndGet(); pool.acquireUninterruptibly();
        try { Thread.sleep(200); return "bike " + id; } catch (InterruptedException e) { throw new IllegalStateException(e); } finally { pool.release(); }
    }
}
