import java.lang.management.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.*;

public class Quiz {
    static void await(CountDownLatch l) { try { l.await(); } catch (InterruptedException e) { } }
    public static void main(String[] args) throws Exception {
        Object a = new Object(), b = new Object();
        CountDownLatch m = new CountDownLatch(2);
        Thread t1 = Thread.ofPlatform().name("T1").daemon().start(() -> { synchronized (a) { m.countDown(); await(m); synchronized (b) { } } });
        Thread t2 = Thread.ofPlatform().name("T2").daemon().start(() -> { synchronized (b) { m.countDown(); await(m); synchronized (a) { } } });
        Lock x = new ReentrantLock(), y = new ReentrantLock();
        CountDownLatch r = new CountDownLatch(2);
        Thread t3 = Thread.ofPlatform().name("T3").daemon().start(() -> { x.lock(); r.countDown(); await(r); y.lock(); });
        Thread t4 = Thread.ofPlatform().name("T4").daemon().start(() -> { y.lock(); r.countDown(); await(r); x.lock(); });
        Thread[] ts = { t1, t2, t3, t4 };
        ThreadMXBean mx = ManagementFactory.getThreadMXBean();
        long[] all;
        while ((all = mx.findDeadlockedThreads()) == null || all.length < 4) Thread.sleep(10);   // 넷 다 엉킬 때까지
        long[] mon = mx.findMonitorDeadlockedThreads();
        System.out.println((mon == null ? 0 : mon.length) + " " + all.length);
        for (Thread t : ts) System.out.println(t.getName() + " " + t.getState() + " " + mx.getThreadInfo(t.threadId()).getLockOwnerName());
    }
}
