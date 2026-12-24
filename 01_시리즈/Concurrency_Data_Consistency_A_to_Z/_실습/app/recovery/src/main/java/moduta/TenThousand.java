package moduta;

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.LockSupport;

/** 확인하고 나서 바꾸는 틀린 코드. 1만 번 우연에 맡긴 시험과, 순서를 정한 시험 한 번. */
class TenThousand {
    static class Bike {
        final AtomicBoolean free = new AtomicBoolean(true); final boolean safe; Runnable afterRead = () -> { };
        Bike(boolean safe) { this.safe = safe; }
        // #region take
        boolean take() {
            if (safe) return free.compareAndSet(true, false);
            if (!free.get()) return false;               // 확인하고
            afterRead.run();                             // 시험이 멈추는 자리
            free.set(false);                             // 나중에 바꿔요
            return true;
        }
        // #endregion
    }
    /** 두 손님이 2ms 안의 아무 때나 와요. 둘 다 성공한 횟수를 세요. */
    static int luck(boolean safe, int rounds) throws Exception {
        var both = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < rounds; i++) {
                var bike = new Bike(safe); Callable<Boolean> one = () -> { LockSupport.parkNanos(ThreadLocalRandom.current().nextLong(2_000_000)); return bike.take(); };
                var a = pool.submit(one); var b = pool.submit(one); if (a.get() & b.get()) both.incrementAndGet();
            }
        }
        return both.get();
    }
    // #region forced
    /** 둘 다 읽은 뒤에야 바꾸게 해요. 운이 끼어들 자리가 없어요. */
    static int forced(boolean safe) throws Exception {
        var bothRead = new CyclicBarrier(2);
        var bike = new Bike(safe);
        bike.afterRead = () -> meet(bothRead);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(bike::take);
            var b = pool.submit(bike::take);
            return (a.get(3, TimeUnit.SECONDS) ? 1 : 0)
                    + (b.get(3, TimeUnit.SECONDS) ? 1 : 0);
        }
    }
    // #endregion
    static void meet(CyclicBarrier b) { try { b.await(2, TimeUnit.SECONDS); } catch (Exception e) { throw new IllegalStateException(e); } }

    public static void main(String[] args) throws Exception {
        for (int run = 1; run <= 3; run++) System.out.printf("%d번째 시험. 틀린 코드를 10,000번: 두 명이 성공한 것 %d번%n", run, luck(false, 10_000));
        System.out.printf("순서를 정한 시험 한 번. 틀린 코드: 성공 %d명, 고친 코드: 성공 %d명%n", forced(false), forced(true));
        if (forced(false) != 2 || forced(true) != 1) throw new AssertionError();
    }
}
