package ch06;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 초당 180건(지도 150, 대여 30)이 제멋대로 도착할 때, 연결 풀 크기마다 얼마나 기다리는지 재요. */
public class PoolSize {
    static final int SECONDS = 12;
    record Seen(double at, double waited, double held) {}          // 도착 시각(초), 빌리기까지, 쥔 시간(ms)

    static void run(int size) throws Exception {
        var seen = new ConcurrentLinkedQueue<Seen>();
        var random = new Random(42);                             // 풀마다 똑같은 도착 순서
        try (var pool = pool(size); var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            long start = System.nanoTime(); double at = 0;
            while (true) {
                at += -Math.log(1 - random.nextDouble()) / 180;  // 평균 1/180초 간격, 들쭉날쭉
                if (at >= SECONDS) break;
                double work = random.nextDouble() < 150.0 / 180 ? 0.020 : 0.050, arrived = at;
                long due = start + (long) (at * 1e9);
                while (System.nanoTime() < due) Thread.sleep(0, 200_000);
                threads.submit(() -> {
                    // #region hold
                    long asked = System.nanoTime();
                    try (var c = pool.getConnection()) {         // 빈 연결이 없으면 여기서 기다려요
                        long got = System.nanoTime();
                        one(c, "SELECT pg_sleep(?)::text", work); // 연결을 쥐고 하는 일
                        long done = System.nanoTime();
                        seen.add(new Seen(arrived, (got - asked) / 1e6, (done - got) / 1e6));
                    }
                    // #endregion
                    return null;
                });
            }
        }
        var waits = seen.stream().map(Seen::waited).toList();
        double rate = seen.size() / (double) SECONDS, hold = mean(seen.stream().map(Seen::held).toList());
        double late = mean(seen.stream().filter(s -> s.at > SECONDS - 3).map(Seen::waited).toList());
        say("%2d  %4.0f/s  %4.1fms  %4.1f개  %6.0fms  %6.0fms  %6.0fms  %6.0fms", size, rate, hold, rate * hold / 1000,
            percentile(waits, 50), percentile(waits, 99), percentile(waits, 100), late);
    }

    public static void main(String[] a) throws Exception {
        say("풀   유입     점유   필요한 수   대기 p50    p99     최대   마지막 3초 평균");
        try (var p = pool(4)) { one(p.getConnection(), "SELECT 1"); }      // 첫 연결의 준비 시간은 빼요
        for (int size : new int[]{4, 5, 8, 12}) run(size);
    }
}
