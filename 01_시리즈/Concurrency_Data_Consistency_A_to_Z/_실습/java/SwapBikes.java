import java.lang.management.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;

/** 자전거 두 대를 한꺼번에 잠가요. 잠그는 순서가 엇갈리면 둘 다 멈춰요. */
public class SwapBikes {
    record Bike(String id, ReentrantLock lock) { Bike(String id) { this(id, new ReentrantLock()); } }

    // #region naive
    /** 받은 순서대로 잠가요. */
    static void swapNaive(Bike first, Bike second, CyclicBarrier gate)
            throws Exception {
        first.lock().lockInterruptibly();
        try {
            gate.await(1, TimeUnit.SECONDS);        // 둘 다 하나씩 쥐었어요
            second.lock().lockInterruptibly();      // 상대가 쥔 것을 기다려요
            try { /* 두 자전거를 바꿔요 */ } finally { second.lock().unlock(); }
        } finally { first.lock().unlock(); }
    }
    // #endregion

    // #region ordered
    /** 누가 불러도 이름이 앞선 자전거부터 잠가요. */
    static void swapOrdered(Bike x, Bike y) throws InterruptedException {
        Bike first = x.id().compareTo(y.id()) < 0 ? x : y;
        Bike second = first == x ? y : x;
        first.lock().lockInterruptibly();
        try {
            second.lock().lockInterruptibly();
            try { /* 두 자전거를 바꿔요 */ } finally { second.lock().unlock(); }
        } finally { first.lock().unlock(); }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        var b17 = new Bike("B17"); var b18 = new Bike("B18");
        var gate = new CyclicBarrier(2);
        var stopped = new AtomicInteger();
        Thread a = start("요청A", () -> swapNaive(b17, b18, gate), stopped);
        Thread b = start("요청B", () -> swapNaive(b18, b17, gate), stopped);
        var bean = ManagementFactory.getThreadMXBean();
        long[] ids;
        while ((ids = bean.findDeadlockedThreads()) == null) Thread.sleep(20);
        System.out.println("[받은 순서대로 잠금] JVM이 찾은 교착");
        var lines = new TreeSet<String>();
        for (ThreadInfo i : bean.getThreadInfo(ids)) lines.add("   " + i.getThreadName() + "가 기다리는 락의 주인: " + i.getLockOwnerName());
        lines.forEach(System.out::println);
        a.interrupt();                                   // 한쪽을 중단하면 풀려요
        a.join(1000); b.join(1000);
        System.out.println("   요청A를 중단한 뒤: A " + a.getState() + ", B " + b.getState() + ", 중단된 작업 " + stopped.get() + "건");

        var done = new AtomicInteger();
        var ts = new ArrayList<Thread>();
        for (int i = 0; i < 4; i++) {
            boolean flip = i % 2 == 0;
            ts.add(start("s" + i, () -> { for (int k = 0; k < 50_000; k++) { if (flip) swapOrdered(b17, b18); else swapOrdered(b18, b17); done.incrementAndGet(); } }, stopped));
        }
        for (var t : ts) t.join(10_000);
        System.out.printf("[이름 순서로 잠금] 엇갈린 요청 %,d건 완료, 교착 %s%n", done.get(), bean.findDeadlockedThreads() == null ? "없음" : "있음");
        if (done.get() != 200_000) throw new AssertionError();
    }
    interface Job { void run() throws Exception; }
    static Thread start(String name, Job job, AtomicInteger stopped) {
        var t = new Thread(() -> { try { job.run(); } catch (Exception e) { stopped.incrementAndGet(); } }, name);
        t.setDaemon(true); t.start(); return t;
    }
}
