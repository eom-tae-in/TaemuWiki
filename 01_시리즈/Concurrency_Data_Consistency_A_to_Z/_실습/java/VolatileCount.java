import java.util.concurrent.atomic.*;

/** 두 스레드가 10만 번씩 1을 더해요. 어느 방법이 20만을 지킬까요? */
public class VolatileCount {
    static volatile int visible;
    static final AtomicInteger atomic = new AtomicInteger();
    static final AtomicInteger looped = new AtomicInteger();
    static final LongAdder retries = new LongAdder();

    // #region cas
    /** 읽고 → 계산하고 → "아직 그대로면" 바꿔요. 그 사이 바뀌었으면 처음부터 다시 해요. */
    static void addOne() {
        while (true) {
            int seen = looped.get();
            int next = seen + 1;
            if (looped.compareAndSet(seen, next)) return;
            retries.increment();                  // 기록
        }
    }
    // #endregion

    static void twice(Runnable step) throws Exception {
        Runnable work = () -> { for (int i = 0; i < 100_000; i++) step.run(); };
        var a = new Thread(work); var b = new Thread(work);
        a.start(); b.start(); a.join(); b.join();
    }

    public static void main(String[] args) throws Exception {
        for (int round = 1; round <= 3; round++) {
            visible = 0; atomic.set(0); looped.set(0); retries.reset();
            twice(() -> visible++);
            twice(atomic::incrementAndGet);
            twice(VolatileCount::addOne);
            System.out.printf("volatile++ %,7d / incrementAndGet %,7d / 직접 만든 CAS 반복 %,7d (다시 한 횟수 %,d)%n",
                    visible, atomic.get(), looped.get(), retries.sum());
            if (atomic.get() != 200_000 || looped.get() != 200_000) throw new AssertionError();
        }
    }
}
