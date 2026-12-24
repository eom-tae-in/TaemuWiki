package ch18;

import com.github.benmanes.caffeine.cache.Caffeine;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** 원본이 고장 나 0.2초 뒤에 실패해요. 합쳐서 기다리던 20명은 어떻게 되나요? */
public class LeaderFails {
    static final AtomicInteger db = new AtomicInteger();
    static String broken() { db.incrementAndGet(); pause(200); throw new IllegalStateException("DB 응답 없음"); }

    public static void main(String[] args) throws Exception {
        say("%-30s %8s %10s  %s", "방법", "원본 조회", "모두 끝나기", "받은 답");
        var cache = Caffeine.newBuilder().<String, String>build();
        run("Caffeine의 get(키, 읽는 법)", () -> cache.get("S1", k -> broken()));
        try (var readers = Executors.newFixedThreadPool(4)) {
            var flight = new SingleFlight<String>(readers);
            run("실패도 함께 받기", () -> flight.get("S1", LeaderFails::broken, 1000));
            var slow = new SingleFlight<String>(readers);
            run("0.1초만 기다리기", () -> slow.get("S1", LeaderFails::broken, 100));

            var left = new SingleFlight<String>(readers);             // 첫 사람이 화면을 닫고 떠나요
            var leader = Thread.ofPlatform().start(() -> told(() -> left.get("S1", () -> { pause(200); return "8:HELD"; }, 1000)));
            pause(50); leader.interrupt();
            say("첫 사람이 떠난 뒤 둘째 사람: %s", told(() -> left.get("S1", () -> "새로 읽음", 1000)));
        }
    }
    static void run(String name, Callable<?> ask) throws Exception {
        db.set(0); long t = System.nanoTime();
        var got = together(20, ask);
        say("%-30s %6d번 %,9.0fms  %s", name, db.get(), (System.nanoTime() - t) / 1e6, new TreeSet<>(got));
    }
}
