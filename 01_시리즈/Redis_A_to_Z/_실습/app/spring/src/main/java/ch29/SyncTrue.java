package ch29;

import boot.Boot;
import lab.*;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cache.annotation.*;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.cache.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** sync = true를 붙이면 몰린 요청이 정말 합쳐지나요? */
@SpringBootConfiguration
@EnableAutoConfiguration
@EnableCaching
@Import(SyncTrue.Query.class)
public class SyncTrue {
    static final AtomicInteger DB = new AtomicInteger();

    public static class Query {
        @Cacheable("bikes") public String plain(String id) { return slow(id); }
        // #region sync
        @Cacheable(cacheNames = "bikes", sync = true)
        public String merged(String id) { return slow(id); }
        // #endregion
        String slow(String id) { DB.incrementAndGet(); pause(200); return id; }
    }
    @Configuration
    @Profile("locking")
    public static class Locking {
        // #region lock
        @Bean
        RedisCacheManager cacheManager(RedisConnectionFactory redis) {
            var writer = RedisCacheWriter.create(redis, w -> w.enableLocking());
            return RedisCacheManager.builder(writer).build();
        }
        // #endregion
    }

    static int calls(java.util.concurrent.Callable<?> work) throws Exception { DB.set(0); together(50, work); return DB.get(); }
    static long took(Query q, String name) throws Exception {
        var n = new AtomicInteger(); long t = System.nanoTime();
        together(5, () -> q.merged(name + n.incrementAndGet())); return (System.nanoTime() - t) / 1_000_000;
    }
    static String about(long ms) { return ms < 600 ? "0.5초 안" : String.format("%.1f초", ms / 1000.0); }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var one = Boot.start(lab.port, null, SyncTrue.class);
             var a = Boot.start(lab.port, null, SyncTrue.class, "spring.profiles.active=locking"); var b = Boot.start(lab.port, null, SyncTrue.class, "spring.profiles.active=locking")) {
            var q = one.getBean(Query.class); var qa = a.getBean(Query.class); var qb = b.getBean(Query.class); var turn = new AtomicInteger();
            say("한 서버에서 50명이 함께");
            say("   그냥:                       원본 %2d번", calls(() -> q.plain("B17")));
            say("   sync = true:                원본 %2d번", calls(() -> q.merged("B18")));
            say("   sync = true + 캐시 잠금:    원본 %2d번 (두 서버로 나눠도 %d번)", calls(() -> qa.merged("B19")), calls(() -> (turn.getAndIncrement() % 2 == 0 ? qa : qb).merged("B20")));
            say("서로 다른 자전거 다섯 대를 함께");
            say("   잠금 없이: %s,  캐시 잠금: %s", about(took(q, "x")), about(took(qa, "y")));
            var stuck = Thread.ofVirtual().start(() -> qa.merged("B30")); pause(80);
            say("잠금 키 %s, 남은 시간 %s (-1은 기한 없음)", lab.cmd().keys("*lock"), lab.cmd().ttl("bikes~lock"));
            stuck.join();
        }
    }
}
