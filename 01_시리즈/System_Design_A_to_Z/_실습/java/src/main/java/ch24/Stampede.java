package ch24;

import static lab.Lab.*;

import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 인기 있는 칸이 만료된 순간 200명이 함께 물어요. 원본 조회는 50ms가 걸려요. */
public class Stampede {
    static final AtomicInteger source = new AtomicInteger();
    static RedisCommands<String, String> redis;
    static String askSource(String key) { source.incrementAndGet(); try { Thread.sleep(50); } catch (InterruptedException e) { throw new IllegalStateException(e); } return key.contains("없는") ? null : "12대"; }

    // #region naive
    static String naive(String key) {
        var v = redis.get(key);
        if (v != null) return v;
        v = askSource(key);                                  // 모두 여기로 와요
        if (v != null) redis.setex(key, 30, v);
        return v;
    }
    // #endregion
    // #region once
    static final ConcurrentHashMap<String, CompletableFuture<String>> asking =
        new ConcurrentHashMap<>();

    static String once(String key) {
        var v = redis.get(key);
        if (v != null) return v.equals("없음") ? null : v;
        var mine = new CompletableFuture<String>();
        var ahead = asking.putIfAbsent(key, mine);
        if (ahead != null) return ahead.join();              // 먼저 간 사람의 답을 나눠 받아요
        try {
            v = redis.get(key);                              // 그 사이 채워졌을 수 있어요
            if (v == null) {
                v = askSource(key);
                if (v == null) redis.setex(key, 5, "없음");   // 없다는 것도 짧게 기억해요
                else redis.setex(key, 30, v);
            }
            v = "없음".equals(v) ? null : v;
            mine.complete(v);
            return v;
        } finally { asking.remove(key, mine); }
    }
    // #endregion
    static void together(String title, String key, java.util.function.UnaryOperator<String> read) throws Exception {
        redis.flushall(); source.set(0); var gate = new CountDownLatch(1); var all = new ArrayList<Future<?>>();
        try (var people = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 200; i++) all.add(people.submit(() -> { gate.await(); return read.apply(key); }));
            Thread.sleep(50); gate.countDown(); for (var f : all) f.get();
        }
        say("%-30s 원본 조회 %3d번", title, source.get());
    }
    public static void main(String[] a) throws Exception {
        redis = RedisClient.create("redis://127.0.0.1:" + redisPort()).connect().sync();
        together("한꺼번에 200명, 저마다", "map:S1", Stampede::naive); together("한꺼번에 200명, 한 명만", "map:S1", Stampede::once);
        redis.flushall(); source.set(0); for (int i = 0; i < 100; i++) naive("map:없는곳"); say("%-30s 원본 조회 %3d번", "없는 대여소를 100번", source.get());
        redis.flushall(); source.set(0); for (int i = 0; i < 100; i++) once("map:없는곳"); say("%-30s 원본 조회 %3d번", "없다는 것도 기억하면", source.get());
        var random = new Random(24); int[] same = new int[90], spread = new int[90];
        for (int i = 0; i < 3000; i++) { same[30]++; spread[30 + random.nextInt(30)]++; }
        say("%n칸 3,000개를 같은 때 채웠을 때 1초에 몰린 만료: 모두 30초면 %,d개, 30~60초로 흩으면 %d개", Arrays.stream(same).max().getAsInt(), Arrays.stream(spread).max().getAsInt());
        System.exit(0);
    }
}
