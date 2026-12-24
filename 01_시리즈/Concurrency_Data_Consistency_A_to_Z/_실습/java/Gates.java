import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 세마포어, 래치, 배리어는 무엇을 세는지가 달라요. */
public class Gates {
    public static void main(String[] args) throws Exception {
        // 세마포어: 동시에 들어간 수
        var permits = new Semaphore(3);
        var inside = new AtomicInteger(); var most = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(10)) {
            for (int i = 0; i < 20; i++) pool.submit(() -> {
                permits.acquire();
                try { most.accumulateAndGet(inside.incrementAndGet(), Math::max); Thread.sleep(10); }
                finally { inside.decrementAndGet(); permits.release(); }
                return null;
            });
        }
        System.out.println("세마포어(3): 작업 20개, 동시에 들어간 가장 많은 수 " + most.get());

        // #region extra
        var gate = new Semaphore(1);
        gate.release();                       // 얻지 않은 쪽이 돌려줬어요
        System.out.println("얻지 않고 release: 허가가 "
                + gate.availablePermits() + "장으로 늘어요");
        // #endregion

        var latch = new CountDownLatch(2);
        latch.countDown(); latch.countDown(); latch.countDown();
        System.out.println("래치(2): 세 번 내려도 " + latch.getCount() + ", 다시 2로 돌릴 방법은 없어요");

        var rounds = new AtomicInteger();
        var barrier = new CyclicBarrier(2, rounds::incrementAndGet);
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 2; i++) pool.submit(() -> { for (int k = 0; k < 3; k++) barrier.await(1, TimeUnit.SECONDS); return null; });
        }
        System.out.println("배리어(2): 둘이 만날 때마다 다시 써서 " + rounds.get() + "번 열림");
        var lonely = new CyclicBarrier(2);
        try { lonely.await(100, TimeUnit.MILLISECONDS); } catch (TimeoutException e) { System.out.println("배리어에 혼자 오면: TimeoutException, 망가짐=" + lonely.isBroken()); }
    }
}
