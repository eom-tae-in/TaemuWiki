package ch18;

import com.github.benmanes.caffeine.cache.*;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** 인기 대여소의 캐시가 막 사라졌어요. 100명이 한꺼번에 물어요. 원본을 몇 번 읽나요? */
public class Stampede {
    static final AtomicInteger db = new AtomicInteger();
    static volatile CountDownLatch gate;                 // 첫 원본 조회를 붙잡아, 나머지가 확실히 겹치게 해요
    static String fromDb() {
        db.incrementAndGet();
        try { gate.await(5, TimeUnit.SECONDS); } catch (InterruptedException e) { throw new IllegalStateException(e); }
        pause(50);
        return "8:HELD";
    }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var readers = Executors.newFixedThreadPool(8)) {
            String key = "lab05:{A:S1}:info";
            var redis = lab.cmd();
            say("%-32s %10s %8s", "방법", "원본 조회", "가장 늦은 답");
            run("저마다 읽기", redis, key, i -> { String v = redis.get(key); return v != null ? v : fromDb(); });
            var one = new SingleFlight<String>(readers);
            run("서버 1대, 요청 합치기", redis, key, i -> one.get(key, Stampede::fromDb, 2000));
            var two = List.of(new SingleFlight<String>(readers), new SingleFlight<String>(readers));
            run("서버 2대, 저마다 합치기", redis, key, i -> two.get(i % 2).get(key, Stampede::fromDb, 2000));
            var both = List.of(new SingleFlight<String>(readers), new SingleFlight<String>(readers));
            run("서버 2대, Redis 표시까지", redis, key, i -> both.get(i % 2).get(key, () -> oneAcrossServers(redis, key), 2000));
        }
    }

    // #region across
    /** 여러 서버 가운데 하나만 읽어요. 표시를 못 잡았으면 남이 채운 값을 기다려요. */
    static String oneAcrossServers(RedisCommands<String, String> redis, String key) {
        String me = UUID.randomUUID().toString(), sign = key + ":loading";
        if ("OK".equals(redis.set(sign, me, SetArgs.Builder.nx().px(3000)))) {
            String v = fromDb();
            redis.setex(key, 30, v);                                 // 표시는 3초 뒤 저절로 사라져요
            return v;
        }
        for (int i = 0; i < 40; i++) {
            pause(25);
            String v = redis.get(key);
            if (v != null) return v;
        }
        throw new IllegalStateException("지금은 보여 줄 수 없어요");      // 기다림에도 끝이 있어요
    }
    // #endregion

    interface Ask { String by(int i) throws Exception; }
    static void run(String name, RedisCommands<String, String> redis, String key, Ask ask) throws Exception {
        redis.del(key, key + ":loading"); db.set(0); gate = new CountDownLatch(1);
        var in = new CountDownLatch(100); var n = new AtomicInteger(); var slow = new ConcurrentSkipListSet<Long>();
        Thread.ofVirtual().start(() -> { try { in.await(); } catch (InterruptedException ignored) { } pause(100); gate.countDown(); });
        var got = together(100, () -> {
            int i = n.getAndIncrement(); in.countDown(); long t = System.nanoTime();
            try { return ask.by(i); } finally { slow.add((System.nanoTime() - t) / 1_000_000); }
        });
        say("%-32s %8d번 %6dms", name, db.get(), slow.last());
        check(100, Collections.frequency(got, "8:HELD"), "모두 답을 받아요");
    }
}
