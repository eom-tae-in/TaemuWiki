import java.lang.management.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;

/**
 * 14-07 Lock과 ReentrantLock.
 *   java LockDemo      → ①~⑥ 전부
 */
public class LockDemo {
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        forgetUnlock();
        tryLocks();
        interruptible();
        fairnessLatency();
        conditions();
        introspection();
    }

    // ───────────── ① unlock을 잊으면 ─────────────
    static void forgetUnlock() throws Exception {
        System.out.println("① 예외가 났는데 finally에서 unlock()을 안 하면");
        ReentrantLock lock = new ReentrantLock();
        Thread t = new Thread(() -> {
            lock.lock();
            int[] arr = new int[1];
            arr[2] = 1;                     // ArrayIndexOutOfBoundsException — unlock()까지 못 감
            lock.unlock();
        }, "worker");
        t.setUncaughtExceptionHandler((th, e) -> System.out.println("   worker 예외: " + e.getClass().getSimpleName()));
        t.start(); t.join();
        System.out.printf("   worker는 %s · 락은? isLocked=%s · 다른 스레드가 1초 tryLock → %s%n",
                t.getState(), lock.isLocked(), lock.tryLock(1, TimeUnit.SECONDS));
        System.out.println("   toString: " + lock);
        System.out.println("   (synchronized였다면 예외로 블록을 나갈 때 자동으로 풀렸을 것 — 13-06)");
    }

    // ───────────── ② tryLock ─────────────
    static void tryLocks() throws Exception {
        System.out.println("② 다른 스레드가 300 ms 쥐고 있는 락을 tryLock");
        ReentrantLock lock = new ReentrantLock();
        CountDownLatch held = new CountDownLatch(1);
        Thread owner = new Thread(() -> { lock.lock(); held.countDown(); sleep(300); lock.unlock(); });
        owner.start(); held.await();
        long t0 = System.nanoTime();
        boolean r1 = lock.tryLock();
        long t1 = System.nanoTime();
        boolean r2 = lock.tryLock(100, TimeUnit.MILLISECONDS);
        long t2 = System.nanoTime();
        boolean r3 = lock.tryLock(500, TimeUnit.MILLISECONDS);
        long t3 = System.nanoTime();
        System.out.printf("   tryLock()            → %s (%.3f ms)%n", r1, (t1 - t0) / 1e6);
        System.out.printf("   tryLock(100 ms)      → %s (%.0f ms 기다림)%n", r2, (t2 - t1) / 1e6);
        System.out.printf("   tryLock(500 ms)      → %s (%.0f ms 만에 얻음 — 주인이 놓자마자)%n", r3, (t3 - t2) / 1e6);
        if (r3) lock.unlock();
        owner.join();
    }

    // ───────────── ③ 인터럽트로 빠져나오기 ─────────────
    static void interruptible() throws Exception {
        System.out.println("③ 락을 기다리는 스레드에 인터럽트 — lock() vs lockInterruptibly() vs synchronized");
        for (int kind = 0; kind < 3; kind++) {
            ReentrantLock lock = new ReentrantLock();
            Object mon = new Object();
            CountDownLatch held = new CountDownLatch(1), release = new CountDownLatch(1);
            Thread owner = new Thread(() -> {
                if (lock.isFair()) { } // 아무 일도 안 함
                lock.lock(); synchronized (mon) { held.countDown(); try { release.await(); } catch (InterruptedException e) { } } lock.unlock();
            });
            owner.start(); held.await();
            AtomicReference<String> outcome = new AtomicReference<>("아직 기다리는 중");
            final int k = kind;
            Thread waiter = new Thread(() -> {
                try {
                    if (k == 0) { lock.lock(); outcome.set("락 얻음"); lock.unlock(); }
                    else if (k == 1) { lock.lockInterruptibly(); outcome.set("락 얻음"); lock.unlock(); }
                    else { synchronized (mon) { outcome.set("락 얻음"); } }
                } catch (InterruptedException e) { outcome.set("InterruptedException으로 빠져나옴"); }
            });
            waiter.start(); sleep(100);
            Thread.State before = waiter.getState();
            waiter.interrupt(); sleep(100);
            System.out.printf("   %-20s 기다리는 상태 %-8s → 인터럽트 100 ms 뒤: %s (상태 %s)%n",
                    k == 0 ? "lock()" : k == 1 ? "lockInterruptibly()" : "synchronized", before, outcome.get(), waiter.getState());
            release.countDown(); owner.join(); waiter.join();
        }
    }

    // ───────────── ④ 공정성: 처리량과 꼬리 지연 ─────────────
    static void fairnessLatency() throws Exception {
        System.out.println("④ 스레드 4개가 1초 동안 락을 잡았다 놓기 — 락을 얻기까지 기다린 시간(μs) 분포");
        for (boolean fair : new boolean[] { false, true }) {
            ReentrantLock lock = new ReentrantLock(fair);
            AtomicBoolean stop = new AtomicBoolean();
            List<long[]> all = new ArrayList<>();
            int[] counts = new int[4];
            Thread[] ts = new Thread[4];
            for (int k = 0; k < 4; k++) {
                final int me = k;
                long[] waits = new long[3_000_000];
                all.add(waits);
                ts[k] = new Thread(() -> {
                    int n = 0;
                    while (!stop.get() && n < waits.length) {
                        long t0 = System.nanoTime();
                        lock.lock();
                        try { waits[n++] = System.nanoTime() - t0; for (int s = 0; s < 20; s++) Thread.onSpinWait(); }
                        finally { lock.unlock(); }
                    }
                    counts[me] = n;
                });
            }
            for (Thread t : ts) t.start();
            Thread.sleep(1000); stop.set(true);
            for (Thread t : ts) t.join();
            int total = Arrays.stream(counts).sum();
            long[] merged = new long[total]; int p = 0;
            for (int k = 0; k < 4; k++) { System.arraycopy(all.get(k), 0, merged, p, counts[k]); p += counts[k]; }
            Arrays.sort(merged);
            System.out.printf("   %-22s 획득 %,9d번 · 스레드별 %s · 대기 p50 %6.1f · p99 %8.1f · 최대 %,9.0f μs%n",
                    fair ? "ReentrantLock(true)" : "ReentrantLock() 비공정", total, Arrays.toString(counts),
                    merged[total / 2] / 1e3, merged[(int) (total * 0.99)] / 1e3, merged[total - 1] / 1e3);
        }
    }

    // ───────────── ⑤ Condition: 조건별 대기실 ─────────────
    static final class SyncBuffer {
        final int[] items; int head, tail, count;
        SyncBuffer(int cap) { items = new int[cap]; }
        synchronized void put(int x) throws InterruptedException { while (count == items.length) wait(); items[tail] = x; tail = (tail + 1) % items.length; count++; notifyAll(); }
        synchronized int take() throws InterruptedException { while (count == 0) wait(); int x = items[head]; head = (head + 1) % items.length; count--; notifyAll(); return x; }
    }
    static final class LockBuffer {
        final int[] items; int head, tail, count;
        final ReentrantLock lock = new ReentrantLock();
        final Condition notFull = lock.newCondition(), notEmpty = lock.newCondition();
        LockBuffer(int cap) { items = new int[cap]; }
        void put(int x) throws InterruptedException {
            lock.lock();
            try { while (count == items.length) notFull.await(); items[tail] = x; tail = (tail + 1) % items.length; count++; notEmpty.signal(); }
            finally { lock.unlock(); }
        }
        int take() throws InterruptedException {
            lock.lock();
            try { while (count == 0) notEmpty.await(); int x = items[head]; head = (head + 1) % items.length; count--; notFull.signal(); return x; }
            finally { lock.unlock(); }
        }
    }

    static void conditions() throws Exception {
        System.out.println("⑤ 유한 버퍼 — synchronized+wait/notifyAll vs ReentrantLock+Condition 둘+signal (3번 중 가장 빠른 값)");
        int[][] configs = { { 1, 1024, 2_000_000 }, { 4, 4, 200_000 } };     // {생산자=소비자 수, 칸, 전체 개수}
        for (int[] cfg : configs) {
            int pc = cfg[0], cap = cfg[1], total = cfg[2];
            for (int kind = 0; kind < 2; kind++) {
                long best = Long.MAX_VALUE; long checksum = 0;
                for (int rep = 0; rep < 3; rep++) {
                    SyncBuffer sb = new SyncBuffer(cap); LockBuffer lb = new LockBuffer(cap);
                    final int k = kind, per = total / pc;
                    AtomicLong sum = new AtomicLong();
                    List<Thread> ts = new ArrayList<>();
                    for (int p = 0; p < pc; p++) ts.add(new Thread(() -> { try { for (int i = 0; i < per; i++) { if (k == 0) sb.put(1); else lb.put(1); } } catch (InterruptedException e) { } }));
                    for (int c = 0; c < pc; c++) ts.add(new Thread(() -> { try { long s = 0; for (int i = 0; i < per; i++) s += (k == 0 ? sb.take() : lb.take()); sum.addAndGet(s); } catch (InterruptedException e) { } }));
                    long t0 = System.nanoTime();
                    for (Thread t : ts) t.start();
                    for (Thread t : ts) t.join();
                    best = Math.min(best, System.nanoTime() - t0);
                    checksum = sum.get();
                }
                System.out.printf("   생산자 %d·소비자 %d·칸 %,5d·%,9d개  %-34s %6.0f ms (합 %,d)%n", pc, pc, cap, total,
                        kind == 0 ? "synchronized + notifyAll" : "Lock + Condition 둘 + signal", best / 1e6, checksum);
            }
        }
        ReentrantLock l = new ReentrantLock();
        try { l.newCondition().await(); } catch (IllegalMonitorStateException | InterruptedException e) { System.out.println("   락 없이 await() → " + e.getClass().getSimpleName()); }
    }

    // ───────────── ⑥ 들여다보기 ─────────────
    static void introspection() throws Exception {
        System.out.println("⑥ ReentrantLock이 알려 주는 것 — synchronized에는 없는 정보");
        ReentrantLock lock = new ReentrantLock();
        lock.lock(); lock.lock();
        List<Thread> waiters = new ArrayList<>();
        for (int i = 0; i < 3; i++) { Thread t = new Thread(() -> { lock.lock(); lock.unlock(); }, "waiter-" + i); waiters.add(t); t.start(); }
        sleep(100);
        System.out.printf("   getHoldCount=%d · isHeldByCurrentThread=%s · getQueueLength=%d · hasQueuedThread(waiter-0)=%s · isFair=%s%n",
                lock.getHoldCount(), lock.isHeldByCurrentThread(), lock.getQueueLength(), lock.hasQueuedThread(waiters.get(0)), lock.isFair());
        ThreadInfo ti = ManagementFactory.getThreadMXBean().getThreadInfo(waiters.get(0).threadId());
        System.out.println("   waiter-0의 ThreadInfo: 상태 " + ti.getThreadState() + " · 기다리는 것 " + ti.getLockName() + " · 주인 " + ti.getLockOwnerName());
        System.out.println("   toString: " + lock);
        lock.unlock(); lock.unlock();
        for (Thread t : waiters) t.join();
    }
}
