import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 13-08 wait·notify 실습 ①~⑥
 */
public class WaitDemo {
    public static void main(String[] args) throws Exception {
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) needsLock();
        if (only.isEmpty() || only.contains("2")) releaseTiming();
        if (only.isEmpty() || only.contains("3")) ifVsWhile();
        if (only.isEmpty() || only.contains("4")) notifyVsNotifyAll();
        if (only.isEmpty() || only.contains("5")) missedSignal();
        if (only.isEmpty() || only.contains("6")) throughput();
    }

    // ① 락 없이 부르면
    static void needsLock() {
        Object o = new Object();
        String a, b;
        try { o.wait(); a = "통과"; } catch (Exception e) { a = e.getClass().getSimpleName(); }
        try { o.notify(); b = "통과"; } catch (Exception e) { b = e.getClass().getSimpleName(); }
        System.out.println("① synchronized 밖에서 o.wait() → " + a + " · o.notify() → " + b);
    }

    // ② wait는 락을 놓고, notify는 놓지 않아요
    static void releaseTiming() throws Exception {
        Object lock = new Object();
        long[] resumedAt = new long[1];
        Thread w = new Thread(() -> {
            synchronized (lock) {
                try { lock.wait(); } catch (InterruptedException e) { }
                resumedAt[0] = System.nanoTime();
            }
        });
        w.start(); Thread.sleep(100);
        long t = System.nanoTime();
        long notifyAt;
        synchronized (lock) {                                                   // w가 wait 중인데 들어갈 수 있나?
            long entered = (System.nanoTime() - t) / 1000;
            lock.notify();
            notifyAt = System.nanoTime();
            Thread.sleep(200);                                                  // notify 후에도 락을 200 ms 더 쥠
            System.out.print("② w가 wait() 중일 때 main이 같은 락에 들어가기까지 " + entered + " μs (wait가 락을 놓음)");
        }
        w.join();
        System.out.printf(" · notify() 뒤 w가 실제로 깨어나기까지 %d ms (notify한 쪽이 락을 놓을 때까지)%n", (resumedAt[0] - notifyAt) / 1_000_000);
    }

    // ③ if로 기다리면
    static void ifVsWhile() throws Exception {
        for (boolean useWhile : new boolean[]{false, true}) {
            int errors = 0, runs = 20;
            for (int r = 0; r < runs; r++) {
                Deque<Integer> q = new ArrayDeque<>();
                AtomicInteger err = new AtomicInteger();
                Runnable consumer = () -> {
                    synchronized (q) {
                        try {
                            if (useWhile) { while (q.isEmpty()) q.wait(); }
                            else { if (q.isEmpty()) q.wait(); }
                            q.removeFirst();
                        } catch (NoSuchElementException e) { err.incrementAndGet(); }
                        catch (InterruptedException e) { }
                    }
                };
                Thread c1 = new Thread(consumer), c2 = new Thread(consumer);
                c1.start(); c2.start();
                Thread.sleep(30);                                               // 둘 다 wait에 들어가게
                synchronized (q) { q.add(1); q.notifyAll(); }                  // 하나만 넣고 둘 다 깨움
                c1.join(300); c2.join(300);
                if (c1.isAlive() || c2.isAlive()) { synchronized (q) { q.add(2); q.notifyAll(); } c1.join(); c2.join(); }
                errors += err.get();
            }
            System.out.println((useWhile ? "   while (q.isEmpty()) wait();" : "③ if (q.isEmpty()) wait();   ") + " 소비자 2명, 원소 1개 + notifyAll, 20번 → NoSuchElementException " + errors + "번");
        }
    }

    // ④ notify 하나만 깨우면 — 생산자 2, 소비자 2, 칸 1개
    static final class Box {
        private Integer item;
        private final boolean all;
        Box(boolean all) { this.all = all; }
        synchronized void put(int v) throws InterruptedException {
            while (item != null) wait();
            item = v;
            if (all) notifyAll(); else notify();
        }
        synchronized int take() throws InterruptedException {
            while (item == null) wait();
            int v = item; item = null;
            if (all) notifyAll(); else notify();
            return v;
        }
    }
    static void notifyVsNotifyAll() throws Exception {
        for (boolean all : new boolean[]{false, true}) {
            int stalls = 0, runs = 10;
            for (int r = 0; r < runs; r++) {
                Box box = new Box(all);
                AtomicLong taken = new AtomicLong();
                int per = 20_000;
                List<Thread> ts = new ArrayList<>();
                for (int i = 0; i < 2; i++) ts.add(Thread.ofPlatform().daemon().start(() -> { try { for (int k = 0; k < per; k++) box.put(k); } catch (InterruptedException e) { } }));
                for (int i = 0; i < 2; i++) ts.add(Thread.ofPlatform().daemon().start(() -> { try { for (int k = 0; k < per; k++) { box.take(); taken.incrementAndGet(); } } catch (InterruptedException e) { } }));
                long deadline = System.nanoTime() + 3_000_000_000L;
                boolean done = false;
                while (System.nanoTime() < deadline) { if (ts.stream().noneMatch(Thread::isAlive)) { done = true; break; } Thread.sleep(10); }
                if (!done) {
                    stalls++;
                    long waiting = ts.stream().filter(t -> t.getState() == Thread.State.WAITING).count();
                    if (stalls == 1) System.out.printf("   (멈춘 예: %,d개 옮긴 뒤 4스레드 중 %d개가 WAITING)%n", taken.get(), waiting);
                    ts.forEach(Thread::interrupt);
                }
            }
            System.out.println((all ? "   notifyAll()" : "④ notify()   ") + " — 생산자 2·소비자 2·칸 1개, 4만 개 옮기기 10번 → 멈춘 횟수 " + stalls);
        }
    }

    // ⑤ 신호를 놓치면
    static void missedSignal() throws Exception {
        Object lock = new Object();
        boolean[] ready = {false};
        synchronized (lock) { ready[0] = true; lock.notifyAll(); }              // 신호를 먼저 보냄
        Thread naive = new Thread(() -> { synchronized (lock) { try { lock.wait(); } catch (InterruptedException e) { } } });
        Thread guarded = new Thread(() -> { synchronized (lock) { try { while (!ready[0]) lock.wait(); } catch (InterruptedException e) { } } });
        naive.setDaemon(true);
        naive.start(); guarded.start();
        naive.join(500); guarded.join(500);
        System.out.println("⑤ notify를 먼저 보낸 뒤 wait → 조건 없이 wait(): 0.5초 뒤 " + (naive.isAlive() ? "아직 기다림(" + naive.getState() + ")" : "끝남")
                + " · while (!ready) wait(): " + (guarded.isAlive() ? "아직 기다림" : "바로 끝남"));
        naive.interrupt();
    }

    // ⑥ 직접 만든 버퍼 vs BlockingQueue
    static final class BoundedBuffer<T> {
        private final Object[] items; private int head, tail, count;
        BoundedBuffer(int cap) { items = new Object[cap]; }
        synchronized void put(T x) throws InterruptedException {
            while (count == items.length) wait();
            items[tail] = x; tail = (tail + 1) % items.length; count++;
            notifyAll();
        }
        @SuppressWarnings("unchecked")
        synchronized T take() throws InterruptedException {
            while (count == 0) wait();
            T x = (T) items[head]; items[head] = null; head = (head + 1) % items.length; count--;
            notifyAll();
            return x;
        }
    }
    static void throughput() throws Exception {
        int n = 2_000_000, cap = 1024;
        System.out.println("⑥ 생산자 1·소비자 1이 200만 개 주고받기 (용량 1,024) — 3번 중 가장 빠른 값");
        for (String kind : new String[]{"wait/notifyAll 버퍼", "ArrayBlockingQueue", "LinkedBlockingQueue"}) {
            long best = Long.MAX_VALUE;
            for (int r = 0; r < 3; r++) {
                BoundedBuffer<Integer> bb = new BoundedBuffer<>(cap);
                BlockingQueue<Integer> q = kind.startsWith("Array") ? new ArrayBlockingQueue<>(cap) : new LinkedBlockingQueue<>(cap);
                boolean mine = kind.startsWith("wait");
                Integer token = 7;
                long t = System.nanoTime();
                Thread p = Thread.ofPlatform().start(() -> { try { for (int i = 0; i < n; i++) { if (mine) bb.put(token); else q.put(token); } } catch (InterruptedException e) { } });
                Thread c = Thread.ofPlatform().start(() -> { try { for (int i = 0; i < n; i++) { if (mine) bb.take(); else q.take(); } } catch (InterruptedException e) { } });
                p.join(); c.join();
                best = Math.min(best, System.nanoTime() - t);
            }
            System.out.printf("   %-22s %,5d ms%n", kind, best / 1_000_000);
        }
    }
}
