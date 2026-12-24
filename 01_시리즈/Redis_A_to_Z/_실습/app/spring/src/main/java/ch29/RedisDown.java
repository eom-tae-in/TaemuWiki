package ch29;

import boot.Boot;
import ch28.BikeView;
import lab.*;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.*;
import org.springframework.cache.interceptor.*;
import org.springframework.context.annotation.*;

import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** Redis가 꺼지면 읽기와 지우기는 어떻게 되나요? 지우기 실패를 누가 알려 주나요? */
@SpringBootConfiguration
@EnableAutoConfiguration
@Import(RedisDown.Query.class)
public class RedisDown {
    static final AtomicInteger DB = new AtomicInteger();

    public static class Query {
        @Cacheable(cacheNames = "bikes", key = "#id") public BikeView find(String id) { DB.incrementAndGet(); return new BikeView(8, "HELD"); }
        @CacheEvict(cacheNames = "bikes", key = "#id") public void evict(String id) { }
    }
    @Configuration @Profile("default") @EnableCaching public static class Defaults { }
    @Configuration @Profile("ours") @Import(CacheConfig.class) public static class Ours { }
    // #region onerror
    @Configuration
    @Profile("lenient")
    @Import(CacheConfig.class)
    public static class Lenient implements CachingConfigurer {
        @Override public CacheErrorHandler errorHandler() {
            return new SimpleCacheErrorHandler() {
                // 읽기와 넣기의 실패는 "캐시에 없음"으로 쳐요. 원본이 대신 답해요
                @Override public void handleCacheGetError(
                        RuntimeException e, Cache c, Object key) { }
                @Override public void handleCachePutError(
                        RuntimeException e, Cache c, Object key, Object v) { }
                // 지우기의 실패는 그대로 던져요. 삼키면 옛값이 남은 줄 몰라요
            };
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        for (String who : new String[]{"default", "default 재시작", "ours", "lenient"})
            try (var lab = Lab.redis(); var road = new Relay(lab.port, 0);
                 var app = Boot.start(road.port(), null, RedisDown.class, "spring.profiles.active=" + who.split(" ")[0], "spring.data.redis.timeout=300ms", "spring.data.redis.connect-timeout=300ms")) {
                var q = app.getBean(Query.class); q.find("B17"); pause(50);
                String key = lab.cli("KEYS", "*");
                road.refuse(true); road.cut(); pause(100); DB.set(0);
                say(switch (who) { case "default" -> "아무 설정 없이"; case "default 재시작" -> "아무 설정 없이, 그사이 앱이 재시작"; case "ours" -> "쓰기를 기다리게 (immediateWrites)"; default -> "읽기 오류는 넘기기"; });
                if (!who.contains("재시작")) say("   읽기:   %s, 원본 %d번", told(() -> q.find("B17")), DB.get());
                say("   지우기: %s", told(() -> { q.evict("B17"); return "오류 없이 끝남"; }));
                if (who.contains("재시작")) app.close();
                road.refuse(false); pause(1500);
                say("   Redis가 돌아온 뒤 남은 값: %s", lab.cli("EXISTS", key).equals("1") ? "그대로 있음" : "없음");
            }
    }
}
