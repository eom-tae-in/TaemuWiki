package bike;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** Redis에 묻는 길의 차단기(42장). 잇달아 실패하면 잠깐 묻지 않고 null을 줘요. */
public final class Circuit {
    private final int limit; private final long restMs;
    private final AtomicInteger failed = new AtomicInteger(); private final AtomicLong openUntil = new AtomicLong();
    public Circuit(int limit, long restMs) { this.limit = limit; this.restMs = restMs; }

    public <T> T call(Supplier<T> ask) {
        long now = System.currentTimeMillis(), until = openUntil.get();
        if (now < until || until > 0 && !openUntil.compareAndSet(until, now + restMs)) return null;
        try { T v = ask.get(); failed.set(0); openUntil.set(0); return v; }
        catch (RuntimeException e) { if (failed.incrementAndGet() >= limit) openUntil.set(now + restMs); return null; }
    }
}
