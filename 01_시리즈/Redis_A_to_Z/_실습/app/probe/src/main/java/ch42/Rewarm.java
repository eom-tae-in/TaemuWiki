package ch42;

import ch40.Times;
import ch41.MoreMemory;
import lab.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static lab.Lab.*;

/** 캐시가 텅 빈 채로 다시 켜졌어요. 손님을 어떻게 다시 받아야 원본이 버틸까요? */
public class Rewarm {
    static final int STATIONS = 3_000, PER_SECOND = 1_500, SECONDS = 4;
    static final AtomicInteger now = new AtomicInteger(), most = new AtomicInteger(), queries = new AtomicInteger();
    static String key(int id) { return "lab05:{A:S" + id + "}:info"; }
    static String fromDb(int id) {                                    // 40ms짜리 조회를 흉내 내요. 동시에 몇 명이 묻는지 세요
        queries.incrementAndGet(); most.accumulateAndGet(now.incrementAndGet(), Math::max);
        try { pause(40); return "역" + id; } finally { now.decrementAndGet(); }
    }

    // #region warm
    /** 많이 찾는 곳부터, 한꺼번에 여덟 곳씩만 미리 읽어 둬요. */
    static void warmUp(Lab lab, int[] popular) {
        try (var eight = Executors.newFixedThreadPool(8)) {
            for (int id : popular)
                eight.submit(() -> lab.cmd().setex(key(id), 300, fromDb(id)));
        }
    }
    // #endregion
    // #region admit
    static final Semaphore seats = new Semaphore(8);
    static String read(Lab lab, int id, boolean limited) throws Exception {
        String v = lab.cmd().get(key(id));
        if (v != null) return v;
        if (limited && !seats.tryAcquire(20, TimeUnit.MILLISECONDS)) return null;   // 안내 문구로
        try { v = fromDb(id); } finally { if (limited) seats.release(); }
        lab.cmd().setex(key(id), 300, v);
        return v;
    }
    // #endregion
    static void run(Lab lab, String title, int warm, boolean limited) throws Exception {
        lab.cmd().flushall(); most.set(0); queries.set(0); long t = System.nanoTime();
        if (warm > 0) warmUp(lab, java.util.stream.IntStream.range(0, warm).toArray());
        double took = (System.nanoTime() - t) / 1e9; int filled = queries.getAndSet(0), warmMost = most.getAndSet(0);
        int n = PER_SECOND * SECONDS; int[] ids = MoreMemory.popular(n, STATIONS, new Random(42)); long[] ns = new long[n]; var less = new AtomicInteger[SECONDS]; Arrays.setAll(less, i -> new AtomicInteger()); var done = new CountDownLatch(n);
        long start = System.nanoTime(); int[] firstSecond = new int[1];
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < n; i++) {
                int me = i; long due = start + i * (1_000_000_000L / PER_SECOND); if (i == PER_SECOND) firstSecond[0] = queries.get();
                for (long left; (left = due - System.nanoTime()) > 0; ) if (left > 200_000) Thread.sleep(0, 100_000); else Thread.onSpinWait();
                pool.submit(() -> { if (read(lab, ids[me], limited) == null) less[me / PER_SECOND].incrementAndGet(); ns[me] = System.nanoTime() - due; done.countDown(); return 0; });
            }
            done.await();
        }
        say("%s 원본에 동시에 %2d명  첫 1초의 조회 %,3d번  p99 %4.1fms%n   1초마다 안내로 바꾼 요청 %s%s", pad(title, 24), most.get(), firstSecond[0], Times.at(99, ns), Arrays.toString(less),
                warm > 0 ? "%n   여는 데 %.1f초, 미리 %d번, 동시에 %d명".formatted(took, filled, warmMost) : "");
    }
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            lab.cmd().ping(); run(lab, "그냥 열기", 0, false);
            run(lab, "인기 600곳을 먼저 채우기", 600, false);
            run(lab, "원본 자리 여덟 개", 0, true);
            run(lab, "둘 다", 600, true);
        }
    }
}
