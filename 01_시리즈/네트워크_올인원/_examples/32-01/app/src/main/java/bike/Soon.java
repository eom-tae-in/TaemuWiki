package bike;

import io.github.resilience4j.circuitbreaker.*;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** 30분 뒤의 자전거 수. ask는 볼 때마다 예측 서버에 묻고, ahead는 미리 물어 Redis에 담아 둔 것을 읽어요 */
@Component @ConditionalOnProperty(name = "role", havingValue = "station")
class Soon {
    static final Logger log = LoggerFactory.getLogger("ride");
    record Answer(List<Integer> bikes) {}
    final StringRedisTemplate redis; final RestClient ai, batch; final String when; final CircuitBreaker breaker; volatile long done;

    Soon(StringRedisTemplate redis, @Value("${ai.when}") String when, @Value("${ai.wait}") int wait, @Value("${ai.breaker}") boolean cut, @Value("${at.ai}") String at) {
        this.redis = redis; this.when = when; ai = client(at, wait); batch = client(at, 5000);
        breaker = cut ? CircuitBreaker.of("ai", CircuitBreakerConfig.custom().slidingWindowSize(20).minimumNumberOfCalls(10)
            .failureRateThreshold(50).waitDurationInOpenState(Duration.ofSeconds(10)).permittedNumberOfCallsInHalfOpenState(3).build()) : null;
    }
    static RestClient client(String at, int wait) {
        var how = new JdkClientHttpRequestFactory(HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(1)).build());
        how.setReadTimeout(Duration.ofMillis(wait));
        return RestClient.builder().baseUrl(at).requestFactory(how).build();
    }
    static List<Integer> ask(RestClient by, int from, int count) { return by.get().uri("/ai/soon?from={f}&count={c}", from, count).retrieve().body(Answer.class).bikes(); }

    /** 예상이 없으면 null이에요. 예측 때문에 대여소 보기가 실패하는 일은 없어요 */
    Integer of(int id) {
        try {
            if (when.equals("ask")) return breaker == null ? ask(ai, id, 1).getFirst() : breaker.executeSupplier(() -> ask(ai, id, 1).getFirst());
            if (when.equals("ahead")) { var v = redis.opsForValue().get("soon:" + id); return v == null ? null : Integer.valueOf(v); }
        } catch (RuntimeException e) { return null; }
        return null;
    }

    /** 대여소 3,000곳을 100곳씩 30번 물어 담아 둬요. 여러 대여도 한 대만 하게 Redis에 표시를 남겨요 */
    @Scheduled(fixedDelay = 1000) void ahead() {
        if (!when.equals("ahead") || !Boolean.TRUE.equals(redis.opsForValue().setIfAbsent("soon-turn", "1", Duration.ofSeconds(30)))) return;
        long t = System.nanoTime();
        try {
            for (int from = 1; from <= 3000; from += 100) {
                var bikes = ask(batch, from, 100); int first = from;
                redis.executePipelined((RedisCallback<Object>) c -> {
                    for (int i = 0; i < bikes.size(); i++) c.stringCommands().setEx(("soon:" + (first + i)).getBytes(), 600, ("" + bikes.get(i)).getBytes());     // 새것이 안 오면 10분 뒤에 사라져요
                    return null;
                });
            }
            log.info("예상 3000곳을 {}ms에 담았어요", (System.nanoTime() - t) / 1_000_000);
        } catch (RuntimeException e) { log.info("예상을 못 받았어요. 담아 둔 것을 계속 써요: {}", e.getClass().getSimpleName()); }
    }
}
