import java.lang.management.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;

/**
 * 13-12 데드락·라이브락·기아.
 *   java DeadlockDemo        → ①~⑥ 전부
 *   java DeadlockDemo 1      → ① 계좌 이체 데드락만
 */
public class DeadlockDemo {
    static final ThreadMXBean MX = ManagementFactory.getThreadMXBean();

    /** 앞 실험에서 멈춘 채 남은 스레드는 빼고, 이번 실험의 스레드 중 데드락에 걸린 것만 */
    static long[] deadlockedAmong(Thread... ts) {
        long[] all = MX.findDeadlockedThreads();
        if (all == null) return null;
        Set<Long> mine = new HashSet<>();
        for (Thread t : ts) mine.add(t.threadId());
        long[] r = Arrays.stream(all).filter(mine::contains).toArray();
        return r.length == 0 ? null : r;
    }

    public static void main(String[] a) throws Exception {
        Set<String> only = new HashSet<>(Arrays.asList(a));
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        if (only.isEmpty() || only.contains("1")) transferDeadlock();
        if (only.isEmpty() || only.contains("2")) ordered();
        if (only.isEmpty() || only.contains("3")) tryLockLivelock();
        if (only.isEmpty() || only.contains("4")) philosophers();
        if (only.isEmpty() || only.contains("5")) starvation();
        if (only.isEmpty() || only.contains("6")) poolDeadlock();
    }

    static final class Account {
        final int id; long balance = 1_000_000;
        final ReentrantLock lock = new ReentrantLock();
        Account(int id) { this.id = id; }
    }

    static void transfer(Account from, Account to, long amt) {
        synchronized (from) {
            synchronized (to) {
                from.balance -= amt; to.balance += amt;
            }
        }
    }

    // ───────────── ① 서로 반대 방향 이체 ─────────────
    static void transferDeadlock() throws Exception {
        System.out.println("① 스레드1은 A→B, 스레드2는 B→A로 계속 이체 (synchronized(from) 안에서 synchronized(to)) — 5번");
        for (int trial = 1; trial <= 5; trial++) {
            Account A = new Account(1), B = new Account(2);
            AtomicLong n1 = new AtomicLong(), n2 = new AtomicLong();
            Thread t1 = new Thread(() -> { while (true) { transfer(A, B, 1); n1.lazySet(n1.get() + 1); } }, "A->B-" + trial);
            Thread t2 = new Thread(() -> { while (true) { transfer(B, A, 1); n2.lazySet(n2.get() + 1); } }, "B->A-" + trial);
            t1.setDaemon(true); t2.setDaemon(true);
            long t0 = System.nanoTime();
            t1.start(); t2.start();
            long[] ids = null;
            while (ids == null && System.nanoTime() - t0 < 5_000_000_000L) { Thread.sleep(1); ids = deadlockedAmong(t1, t2); }
            double ms = (System.nanoTime() - t0) / 1e6;
            if (ids == null) { System.out.printf("   %d번째: 5초 동안 데드락 없음%n", trial); continue; }
            System.out.printf("   %d번째: %.0f ms 만에 데드락 — 그때까지 이체 %,d번 / %,d번%n", trial, ms, n1.get(), n2.get());
            if (trial == 1) {
                for (ThreadInfo ti : MX.getThreadInfo(ids)) {
                    System.out.printf("      %s: %s, 기다리는 락 %s, 그 락의 주인 %s%n", ti.getThreadName(), ti.getThreadState(),
                            ti.getLockName().replace("DeadlockDemo$", ""), ti.getLockOwnerName());
                }
                jcmdDeadlockSection();
            }
        }
    }

    static void jcmdDeadlockSection() throws Exception {
        Process p = new ProcessBuilder("jcmd", String.valueOf(ProcessHandle.current().pid()), "Thread.print").redirectErrorStream(true).start();
        List<String> lines = new String(p.getInputStream().readAllBytes()).lines().toList();
        p.waitFor();
        int at = -1;
        for (int i = 0; i < lines.size(); i++) if (lines.get(i).startsWith("Found one Java-level deadlock")) { at = i; break; }
        if (at < 0) { System.out.println("      (jcmd 출력에서 데드락 구간을 못 찾음)"); return; }
        System.out.println("      jcmd <pid> Thread.print 의 마지막 부분:");
        for (int i = at; i < Math.min(lines.size(), at + 30); i++) {
            String l = lines.get(i);
            if (l.startsWith("Java stack information")) break;
            if (!l.isBlank()) System.out.println("      | " + l.replace("DeadlockDemo$", ""));
        }
    }

    // ───────────── ② 락 순서 정하기 ─────────────
    static void transferOrdered(Account from, Account to, long amt) {
        Account first = from.id < to.id ? from : to, second = first == from ? to : from;
        synchronized (first) {
            synchronized (second) {
                from.balance -= amt; to.balance += amt;
            }
        }
    }

    static void ordered() throws Exception {
        System.out.println("② 항상 id가 작은 계좌부터 잠그기 — 스레드 2개가 반대 방향으로 각 1,000만 번 (3번)");
        for (int trial = 1; trial <= 3; trial++) {
            Account A = new Account(1), B = new Account(2);
            Thread t1 = new Thread(() -> { for (int i = 0; i < 10_000_000; i++) transferOrdered(A, B, 1); });
            Thread t2 = new Thread(() -> { for (int i = 0; i < 10_000_000; i++) transferOrdered(B, A, 1); });
            long t0 = System.nanoTime();
            t1.start(); t2.start(); t1.join(); t2.join();
            System.out.printf("   %d번째: %.0f ms, 데드락 없음, 잔액 합 %,d (처음 2,000,000)%n", trial, (System.nanoTime() - t0) / 1e6, A.balance + B.balance);
        }
    }

    // ───────────── ③ tryLock과 라이브락 ─────────────
    static long xorshift(long x) { x ^= x << 13; x ^= x >>> 7; x ^= x << 17; return x; }

    static long transferTry(Account from, Account to, long amt, boolean backoff, long[] seed) {
        long retries = 0;
        while (true) {
            if (from.lock.tryLock()) {
                try {
                    // (from을 잡고 나서 to를 잡기 전의 짧은 작업)
                    for (int k = 0; k < 20; k++) Thread.onSpinWait();
                    if (to.lock.tryLock()) {
                        try { from.balance -= amt; to.balance += amt; return retries; }
                        finally { to.lock.unlock(); }
                    }
                } finally { from.lock.unlock(); }
            }
            retries++;
            if (backoff) {
                seed[0] = xorshift(seed[0]);
                long spins = (seed[0] >>> 1) % 200;          // 0~199번 쉬었다가 다시
                for (long k = 0; k < spins; k++) Thread.onSpinWait();
            }
        }
    }

    static void tryLockLivelock() throws Exception {
        System.out.println("③ tryLock으로 둘 다 못 잡으면 놓고 다시 — 반대 방향으로 각 20만 번 (각 3번)");
        for (boolean backoff : new boolean[] { false, true }) {
            for (int trial = 1; trial <= 3; trial++) {
                Account A = new Account(1), B = new Account(2);
                long[] r = new long[2];
                Thread t1 = new Thread(() -> { long[] s = { 0x9E3779B97F4A7C15L }; for (int i = 0; i < 200_000; i++) r[0] += transferTry(A, B, 1, backoff, s); });
                Thread t2 = new Thread(() -> { long[] s = { 0xD1B54A32D192ED03L }; for (int i = 0; i < 200_000; i++) r[1] += transferTry(B, A, 1, backoff, s); });
                long t0 = System.nanoTime();
                t1.start(); t2.start(); t1.join(); t2.join();
                System.out.printf("   %-26s %d번째: %6.0f ms, 실패 후 재시도 %,d번 (이체 1번당 %.2f번)%n",
                        backoff ? "무작위로 잠깐 쉬고 다시" : "곧바로 다시", trial, (System.nanoTime() - t0) / 1e6, r[0] + r[1], (r[0] + r[1]) / 400_000.0);
            }
        }
    }

    // ───────────── ④ 식사하는 철학자 ─────────────
    static void philosophers() throws Exception {
        System.out.println("④ 철학자 5명, 포크 5개 — 각자 왼쪽 포크 → 오른쪽 포크 (2초)");
        for (int variant = 0; variant < 2; variant++) {
            Object[] forks = new Object[5];
            for (int i = 0; i < 5; i++) forks[i] = new Object();
            long[] meals = new long[5];
            Thread[] ts = new Thread[5];
            for (int i = 0; i < 5; i++) {
                final int me = i;
                Object left = forks[i], right = forks[(i + 1) % 5];
                Object first = (variant == 1 && me == 4) ? right : left;      // 마지막 철학자만 반대로
                Object second = first == left ? right : left;
                ts[i] = new Thread(() -> {
                    while (!Thread.currentThread().isInterrupted()) {
                        synchronized (first) {
                            for (int k = 0; k < 50; k++) Thread.onSpinWait();   // 포크 하나 들고 잠깐
                            synchronized (second) { meals[me]++; }
                        }
                    }
                }, "phil" + i + (variant == 0 ? "" : "-ordered"));
                ts[i].setDaemon(true);
            }
            for (Thread t : ts) t.start();
            long t0 = System.nanoTime();
            long[] ids = null;
            while (ids == null && System.nanoTime() - t0 < 2_000_000_000L) { Thread.sleep(5); ids = deadlockedAmong(ts); }
            for (Thread t : ts) t.interrupt();
            String label = variant == 0 ? "모두 왼쪽 먼저" : "4번만 오른쪽 먼저(순서 정하기)";
            if (ids != null) System.out.printf("   %-30s %.0f ms 만에 데드락 (%d명 모두 멈춤), 그때까지 식사 %s%n", label, (System.nanoTime() - t0) / 1e6, ids.length, Arrays.toString(meals));
            else { Thread.sleep(50); System.out.printf("   %-30s 2초 동안 데드락 없음, 식사 %s%n", label, Arrays.toString(meals)); }
        }
    }

    // ───────────── ⑤ 기아 ─────────────
    static void starvation() throws Exception {
        System.out.println("⑤ 두 스레드가 같은 락을 1초 동안 잡았다 놓기를 반복 — 한쪽은 놓자마자 다시, 한쪽은 놓은 뒤 잠깐 다른 일");
        for (int kd = 0; kd < 3; kd++) {
            final int kind = kd;
            Object mon = new Object();
            ReentrantLock rl = new ReentrantLock(kind == 2);
            long[] cnt = new long[2];
            AtomicBoolean stop = new AtomicBoolean();
            Thread[] ts = new Thread[2];
            for (int k = 0; k < 2; k++) {
                final int me = k;
                ts[k] = new Thread(() -> {
                    while (!stop.get()) {
                        if (kind == 0) { synchronized (mon) { cnt[me]++; for (int s = 0; s < 30; s++) Thread.onSpinWait(); } }
                        else { rl.lock(); try { cnt[me]++; for (int s = 0; s < 30; s++) Thread.onSpinWait(); } finally { rl.unlock(); } }
                        if (me == 1) for (int s = 0; s < 30; s++) Thread.onSpinWait();     // 스레드1만 놓은 뒤 잠깐 다른 일
                    }
                });
            }
            for (Thread t : ts) t.start();
            Thread.sleep(1000);
            stop.set(true);
            for (Thread t : ts) t.join();
            long total = cnt[0] + cnt[1];
            System.out.printf("   %-24s 스레드0(바로 다시) %,10d번 %5.1f%% · 스레드1(쉬었다) %,10d번 %5.1f%%%n",
                    kind == 0 ? "synchronized" : kind == 1 ? "ReentrantLock()" : "ReentrantLock(true) 공정", cnt[0], 100.0 * cnt[0] / total, cnt[1], 100.0 * cnt[1] / total);
        }
    }

    // ───────────── ⑥ 스레드 풀 데드락 ─────────────
    static void poolDeadlock() throws Exception {
        System.out.println("⑥ 스레드 1개짜리 풀에서, 작업이 하위 작업을 같은 풀에 넣고 get()으로 기다림");
        ExecutorService pool = Executors.newFixedThreadPool(1, r -> { Thread t = new Thread(r, "pool-worker"); t.setDaemon(true); return t; });
        Future<String> outer = pool.submit(() -> {
            Future<String> inner = pool.submit(() -> "하위 결과");
            return "상위 + " + inner.get();                          // 하위 작업은 큐에서 내 스레드를 기다림
        });
        try {
            System.out.println("   결과: " + outer.get(2, TimeUnit.SECONDS));
        } catch (TimeoutException e) {
            Thread worker = Thread.getAllStackTraces().keySet().stream().filter(t -> t.getName().equals("pool-worker")).findFirst().orElseThrow();
            System.out.println("   2초 뒤 TimeoutException — pool-worker 상태 " + worker.getState()
                    + ", 데드락 탐지(findDeadlockedThreads) 결과에 포함? " + (deadlockedAmong(worker) != null));
            StackTraceElement[] st = worker.getStackTrace();
            for (int i = 0; i < Math.min(st.length, 6); i++) System.out.println("      at " + st[i]);
        }
        ExecutorService pool2 = Executors.newFixedThreadPool(2);
        Future<String> outer2 = pool2.submit(() -> "상위 + " + pool2.submit(() -> "하위 결과").get());
        System.out.println("   스레드 2개짜리 풀이면: " + outer2.get(2, TimeUnit.SECONDS));
        pool2.shutdown();
    }
}
