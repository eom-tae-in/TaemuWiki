package ch31;

import io.lettuce.core.api.StatefulConnection;
import io.lettuce.core.api.StatefulRedisConnection;
import lab.Lab;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.*;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.concurrent.*;

import static lab.Lab.*;

/** 연결은 몇 개가 필요한가요? 기다리는 명령이 끼면 남의 GET도 기다리나요? */
public class OneConnection {
    static LettuceConnectionFactory factory(int port, LettuceClientConfiguration c) { var f = new LettuceConnectionFactory(new RedisStandaloneConfiguration("127.0.0.1", port), c); f.afterPropertiesSet(); f.start(); return f; }
    static long clients(Lab lab) { return lab.cli("CLIENT", "LIST").lines().filter(l -> l.contains("lib-name=Lettuce") || l.contains("lib-name=redis-java")).count(); }
    static long ms(Callable<?> work) throws Exception { long t = System.nanoTime(); work.call(); return (System.nanoTime() - t) / 1_000_000; }
    static String about(long ms) { return ms < 100 ? "0.1초 안" : String.format("%.1f초", ms / 1000.0); }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var f = factory(lab.port, LettuceClientConfiguration.defaultConfiguration());
            var redis = new StringRedisTemplate(f); redis.opsForValue().set("k", "v");
            together(200, () -> { for (int i = 0; i < 50; i++) redis.opsForValue().get("k"); return null; });
            say("스레드 200개가 GET 10,000번: Redis에 열린 연결 %d개", clients(lab));

            StatefulRedisConnection<String, String> raw = lab.client().connect();
            var waiting = pool.submit(() -> raw.sync().blpop(1, "empty")); pause(100);
            long same = ms(() -> raw.sync().get("k")); waiting.get();
            say("Lettuce의 한 연결에서 BLPOP 1초와 GET을 함께: GET이 %s 걸림", about(same)); raw.close();

            var pops = new java.util.ArrayList<Future<?>>();
            for (int i = 0; i < 10; i++) pops.add(pool.submit(() -> redis.opsForList().leftPop("empty", Duration.ofSeconds(1)))); pause(400);
            long open = clients(lab); long other = ms(() -> redis.opsForValue().get("k"));
            say("스프링 템플릿으로 BLPOP 10개와 GET을 함께: GET은 %s, 열린 연결 %d개", about(other), open);
            for (var p : pops) p.get();
            f.destroy();

            // #region pool
            var four = new GenericObjectPoolConfig<StatefulConnection<?, ?>>();
            four.setMaxTotal(4);                                  // 따로 쓰는 연결은 넷까지
            four.setMaxWait(Duration.ofMillis(300));              // 빌리려고 기다리는 한도
            var pooled = LettucePoolingClientConfiguration.builder().poolConfig(four).build();
            // #endregion
            var g = factory(lab.port, pooled); var small = new StringRedisTemplate(g); small.opsForValue().set("k", "v");
            var all = together(10, () -> { small.opsForList().leftPop("empty", Duration.ofSeconds(1)); return "끝까지 기다림"; });
            var count = new java.util.TreeMap<String, Integer>(); all.forEach(r -> count.merge(r, 1, Integer::sum));
            say("풀이 4개일 때 BLPOP 10개: %s", count);
            var both = together(10, () -> { small.opsForValue().get("k"); return "GET 성공"; }); say("풀이 4개여도 함께 쓰는 연결의 GET 10개: %s", new java.util.TreeSet<>(both));
            g.destroy();
        }
    }
}
