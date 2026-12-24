package ch42;

import io.lettuce.core.*;
import lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Supplier;

import static lab.Lab.*;

/** Redis가 3초 멈춰요. 그동안 요청들이 기다린 시간을 모두 더하면 얼마일까요? */
public class Waste {
    static void run(Lab lab, String title, Duration timeout, Breaker breaker) throws Exception {
        var client = RedisClient.create(RedisURI.builder().withHost("127.0.0.1").withPort(lab.port).withTimeout(timeout).build()); var redis = client.connect().sync();
        for (int i = 0; i < 500; i++) redis.get("lab05:x");
        var waited = new LongAdder(); var asked = new AtomicInteger(); var firstOk = new AtomicLong(); var thaw = new AtomicLong(Long.MAX_VALUE);
        sh("docker", "pause", lab.container); long start = System.nanoTime();
        Thread.ofPlatform().daemon().start(() -> { pause(3000); sh("docker", "unpause", lab.container); thaw.set(System.nanoTime()); });
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 1000; i++) {                               // 초마다 200명, 5초
                pause(5);
                pool.submit(() -> {
                    long t = System.nanoTime(); Supplier<String> ask = () -> { if (System.nanoTime() < thaw.get()) asked.incrementAndGet(); return redis.get("lab05:x"); }; String v = null;
                    try { v = breaker == null ? ask.get() : breaker.call(ask); } catch (RedisException e) { /* 다음 방법으로 */ }
                    long now = System.nanoTime(); waited.add(now - t); if (v != null && now > thaw.get()) firstOk.compareAndSet(0, now);
                });
            }
        }
        say("%s 물은 요청 %,3d번   기다린 시간의 합 %5.1f초   풀린 뒤 다시 쓰기까지 %.2f초", pad(title, 16), asked.get(), waited.sum() / 1e9, (firstOk.get() - thaw.get()) / 1e9);
        client.shutdown(0, 0, TimeUnit.SECONDS);
    }
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            lab.cmd().set("lab05:x", "12");
            run(lab, "1초 기다리기", Duration.ofSeconds(1), null);
            run(lab, "0.1초 기다리기", Duration.ofMillis(100), null);
            run(lab, "0.1초와 차단기", Duration.ofMillis(100), new Breaker(5, 500));
        }
    }
}
