package ch42;

import java.util.concurrent.atomic.*;
import java.util.function.Supplier;

/** 가장 작은 차단기. 잇달아 실패하면 잠깐 묻지 않고, 쉬는 시간이 끝나면 한 명만 보내 봐요. */
public final class Breaker {
    // #region breaker
    private final int limit; private final long restMs;
    private final AtomicInteger failed = new AtomicInteger();
    private final AtomicLong openUntil = new AtomicLong();       // 이 시각까지 쉬어요

    public Breaker(int limit, long restMs) { this.limit = limit; this.restMs = restMs; }

    /** 쉬는 중이거나 실패하면 null. 부르는 쪽은 null이면 다음 방법으로 가요. */
    public <T> T call(Supplier<T> ask) {
        long now = System.currentTimeMillis(), until = openUntil.get();
        if (now < until) return null;                            // 쉬는 중
        if (until > 0 && !openUntil.compareAndSet(until, now + restMs))
            return null;                                         // 확인하러 간 사람은 한 명이면 돼요
        try {
            T v = ask.get();
            failed.set(0); openUntil.set(0);                     // 되니까 다시 열어요
            return v;
        } catch (RuntimeException e) {
            if (failed.incrementAndGet() >= limit) openUntil.set(now + restMs);
            return null;
        }
    }
    // #endregion
}
