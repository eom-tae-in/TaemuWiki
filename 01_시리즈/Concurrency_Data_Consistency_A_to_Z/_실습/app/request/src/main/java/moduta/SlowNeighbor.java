package moduta;

import static moduta.Each.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 자물쇠 서비스가 느려졌어요. 자물쇠와 상관없는 지도 요청은 어떻게 될까요? 일꾼은 10명이에요. */
class SlowNeighbor {
    static final AtomicInteger lockCalls = new AtomicInteger();
    /** 1초 걸리는 자물쇠 서비스. limit까지만 기다려요. */
    static boolean lock(long limitMs) throws InterruptedException {
        lockCalls.incrementAndGet(); Thread.sleep(Math.min(limitMs, 1000)); return limitMs >= 1000;
    }
    interface Guard { boolean unlock() throws Exception; }

    static final Semaphore room = new Semaphore(3);
    // #region limited
    static boolean limited() throws InterruptedException {
        if (!room.tryAcquire()) return false;          // 셋이 이미 기다려요. 바로 거절
        try { return lock(200); } finally { room.release(); }
    }
    // #endregion
    static final Breaker breaker = new Breaker(5, 1000);
    // #region broken
    static boolean withBreaker() throws InterruptedException {
        if (!breaker.allow()) return false;            // 부르지 않고 바로 거절
        boolean ok = false;
        try { return ok = lock(200); }                 // 예외가 나도 실패로 세요
        finally { if (ok) breaker.succeeded(); else breaker.failed(); }
    }
    // #endregion

    static void run(String name, Guard guard) throws Exception {
        lockCalls.set(0);
        try (var workers = Executors.newFixedThreadPool(10)) {
            var maps = new ArrayList<Future<Long>>();
            for (int i = 0; i < 40; i++) {                                  // 5ms마다 열기 하나와 지도 하나가 와요
                workers.submit(guard::unlock); long came = System.nanoTime();
                maps.add(workers.submit(() -> { Thread.sleep(5); return (System.nanoTime() - came) / 1_000_000; }));
                Thread.sleep(5);
            }
            long worst = 0; for (var m : maps) worst = Math.max(worst, m.get(30, TimeUnit.SECONDS));
            say("%s: 지도가 가장 오래 걸린 시간 %.1f초, 자물쇠 서비스를 부른 수 %d", name, worst / 1000.0, lockCalls.get());
        }
    }
    public static void main(String[] args) throws Exception {
        run("그냥 부름", () -> lock(1000));
        run("0.2초까지만 기다림", () -> lock(200));
        run("0.2초, 동시에 셋까지", SlowNeighbor::limited);
        run("0.2초, 차단기", SlowNeighbor::withBreaker);
        say("차단기의 상태: %s", breaker.state()); Thread.sleep(1100);
        say("1초 뒤 첫 요청은 보내 봄: %s, 그사이 다른 요청: %s", breaker.allow(), breaker.allow()); breaker.succeeded();
        say("성공하면: %s", breaker.state());
        System.exit(0);
    }
}
