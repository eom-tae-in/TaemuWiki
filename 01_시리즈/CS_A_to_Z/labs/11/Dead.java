import java.util.concurrent.*;
import java.util.concurrent.locks.*;

/** 교착을 일부러 만들고, 순서를 맞춰서 없애요. */
public class Dead {
    static final ReentrantLock B17 = new ReentrantLock(), B18 = new ReentrantLock();

    static boolean both(ReentrantLock first, ReentrantLock second, CyclicBarrier meet) {
        first.lock();
        try {
            try { meet.await(300, TimeUnit.MILLISECONDS); } catch (Exception e) { }          // 둘 다 하나씩 쥔 순간을 만들어요
            if (!second.tryLock(700, TimeUnit.MILLISECONDS)) return false;                   // lock()이었다면 영원히 기다려요
            try { return true; } finally { second.unlock(); }
        } catch (InterruptedException e) { return false; } finally { first.unlock(); }
    }

    public static void main(String[] args) throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var m1 = new CyclicBarrier(2);
            var a = pool.submit(() -> both(B17, B18, m1)); var b = pool.submit(() -> both(B18, B17, m1));
            System.out.println("서로 다른 순서로 잠그면  둘 다 성공? " + (a.get() && b.get()));
            var m2 = new CyclicBarrier(2);
            var c = pool.submit(() -> both(B17, B18, m2)); var d = pool.submit(() -> both(B17, B18, m2));
            System.out.println("같은 순서로 잠그면      둘 다 성공? " + (c.get() && d.get()));
        }
        // synchronized로 진짜 교착을 만들고 JVM에게 물어요
        Object p = new Object(), q = new Object(); var meet = new CountDownLatch(2);
        for (var pair : new Object[][]{{p, q}, {q, p}}) {
            var t = new Thread(() -> { synchronized (pair[0]) { meet.countDown(); try { meet.await(); } catch (InterruptedException e) { } synchronized (pair[1]) { } } }, "대여-" + (pair[0] == p ? 1 : 2));
            t.setDaemon(true); t.start();
        }
        var bean = java.lang.management.ManagementFactory.getThreadMXBean();
        long[] ids; while ((ids = bean.findDeadlockedThreads()) == null) Thread.onSpinWait();
        for (var info : bean.getThreadInfo(ids)) System.out.println("JVM이 찾은 교착: " + info.getThreadName() + "이(가) 기다리는 것을 쥔 스레드는 " + info.getLockOwnerName());
    }
}
