import java.lang.management.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;
import java.util.stream.*;
import jdk.jfr.consumer.RecordingStream;

/**
 * 14-21 동시성 버그 디버깅과 테스트.
 *   java DebugDemo      → ①~⑥ 전부 (①은 jcmd로 자기 자신의 스레드 덤프를 떠요)
 */
public class DebugDemo {
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        threadDump();
        contentionStats();
        jfrContention();
        flakyTest();
        litmus();
        threadLeak();
    }

    // ───────────── ① 스레드 덤프 읽기 ─────────────
    static void threadDump() throws Exception {
        System.out.println("① jcmd <pid> Thread.print — 네 가지 모습의 스레드를 만들어 두고 덤프에서 찾기");
        Object monA = new Object(), monB = new Object(), hot = new Object();
        ReentrantLock rl = new ReentrantLock();
        CountDownLatch never = new CountDownLatch(1);
        // 교착: dl-1은 monA → monB, dl-2는 monB → monA
        Thread d1 = new Thread(() -> { synchronized (monA) { sleep(50); synchronized (monB) { } } }, "dl-1");
        Thread d2 = new Thread(() -> { synchronized (monB) { sleep(50); synchronized (monA) { } } }, "dl-2");
        // hot을 쥐고 오래 일하는 스레드와, 그걸 기다리는 스레드
        Thread holder = new Thread(() -> { synchronized (hot) { sleep(3000); } }, "holder");
        Thread blocked = new Thread(() -> { sleep(30); synchronized (hot) { } }, "blocked-on-hot");
        // ReentrantLock을 쥔 채 래치를 기다리는 스레드 + 그 락을 기다리는 스레드
        Thread rlHolder = new Thread(() -> { rl.lock(); try { never.await(); } catch (InterruptedException e) { } finally { rl.unlock(); } }, "rl-holder");
        Thread rlWaiter = new Thread(() -> { sleep(30); rl.lock(); rl.unlock(); }, "rl-waiter");
        for (Thread t : List.of(d1, d2, holder, blocked, rlHolder, rlWaiter)) { t.setDaemon(true); t.start(); }
        sleep(400);
        long pid = ProcessHandle.current().pid();
        String jcmd = Path.of(System.getProperty("java.home"), "bin", "jcmd").toString();
        Process p = new ProcessBuilder(jcmd, String.valueOf(pid), "Thread.print", "-l").redirectErrorStream(true).start();
        String dump = new String(p.getInputStream().readAllBytes());
        p.waitFor();
        for (String name : List.of("dl-1", "blocked-on-hot", "rl-holder", "rl-waiter")) {
            int at = dump.indexOf("\"" + name + "\"");
            if (at < 0) continue;
            int end = dump.indexOf("\n\n\"", at);
            List<String> lines = dump.substring(at, end).lines()
                    .filter(l -> l.startsWith("\"") || l.contains("java.lang.Thread.State") || l.contains("waiting to lock") || l.contains("- locked")
                            || l.contains("parking to wait for") || l.contains("Locked ownable") || l.trim().startsWith("- <0x") || l.contains("- None"))
                    .map(l -> l.startsWith("\"") ? l.replaceAll(" #\\d+.*", "") : l).toList();
            System.out.println("   " + String.join("\n   ", lines));
        }
        int dl = dump.indexOf("Found one Java-level deadlock");
        if (dl >= 0) {
            String sec = dump.substring(dl, Math.min(dump.length(), dump.indexOf("\n\n", dl + 40) > 0 ? dump.indexOf("\n\n", dl + 40) : dl + 600));
            System.out.println("   " + String.join("\n   ", sec.lines().filter(l -> !l.isBlank() && !l.startsWith("=")).limit(8).toList()));
        }
        never.countDown();
    }

    // ───────────── ② ThreadMXBean으로 경합 재기 ─────────────
    static void contentionStats() throws Exception {
        System.out.println("② ThreadMXBean 경합 통계 — 스레드 4개가 synchronized 하나를 두고 2초");
        ThreadMXBean mx = ManagementFactory.getThreadMXBean();
        mx.setThreadContentionMonitoringEnabled(true);
        Object lock = new Object();
        AtomicBoolean stop = new AtomicBoolean();
        List<Thread> ts = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Thread t = new Thread(() -> { while (!stop.get()) synchronized (lock) { long x = System.nanoTime(); while (System.nanoTime() - x < 200_000) Thread.onSpinWait(); } }, "worker-" + i);
            ts.add(t); t.start();
        }
        sleep(2000);
        List<ThreadInfo> infos = ts.stream().map(t -> mx.getThreadInfo(t.threadId())).toList();
        long[] cpu = ts.stream().mapToLong(t -> mx.getThreadCpuTime(t.threadId())).toArray();
        stop.set(true);
        for (Thread t : ts) t.join();
        for (int i = 0; i < ts.size(); i++) {
            Thread t = ts.get(i); ThreadInfo ti = infos.get(i);
            System.out.printf("   %s: BLOCKED %,5d번 · 막혀 있던 시간 %,5d ms · CPU %,5d ms%n", t.getName(), ti.getBlockedCount(), ti.getBlockedTime(), cpu[i] / 1_000_000);
        }
        long[] dead = mx.findDeadlockedThreads();
        System.out.println("   findDeadlockedThreads() → " + (dead == null ? "null (지금은 ①의 dl-1·dl-2만)" : dead.length + "개 스레드: " +
                Arrays.stream(mx.getThreadInfo(dead)).map(ThreadInfo::getThreadName).sorted().toList()));
    }

    // ───────────── ③ JFR로 경합 찾기 ─────────────
    static final class Inventory { synchronized void reserve() { long x = System.nanoTime(); while (System.nanoTime() - x < 30_000_000) Thread.onSpinWait(); } }
    static void jfrContention() throws Exception {
        System.out.println("③ JFR jdk.JavaMonitorEnter(10 ms 이상) · jdk.ThreadPark(10 ms 이상) — 어떤 락에서 누가 얼마나 기다렸나");
        Map<String, LongSummaryStatistics> byMonitor = new ConcurrentHashMap<>();
        try (RecordingStream rs = new RecordingStream()) {
            rs.enable("jdk.JavaMonitorEnter").withThreshold(Duration.ofMillis(10));
            rs.enable("jdk.ThreadPark").withThreshold(Duration.ofMillis(10));
            rs.onEvent("jdk.JavaMonitorEnter", e -> byMonitor.computeIfAbsent("monitor " + e.getClass("monitorClass").getName(), k -> new LongSummaryStatistics()).accept(e.getDuration().toMillis()));
            rs.onEvent("jdk.ThreadPark", e -> { var c = e.getClass("parkedClass"); byMonitor.computeIfAbsent("park " + (c == null ? "?" : c.getName()), k -> new LongSummaryStatistics()).accept(e.getDuration().toMillis()); });
            rs.startAsync();
            Inventory inv = new Inventory();
            ReentrantLock orderLock = new ReentrantLock();
            try (ExecutorService ex = Executors.newFixedThreadPool(4)) {
                for (int i = 0; i < 12; i++) ex.submit(inv::reserve);
                for (int i = 0; i < 8; i++) ex.submit(() -> { orderLock.lock(); try { sleep(20); } finally { orderLock.unlock(); } });
            }
            sleep(1500);
        }
        byMonitor.entrySet().stream().filter(e -> !e.getKey().contains("ThreadPoolExecutor") && !e.getKey().contains("LinkedBlockingQueue")).sorted(Map.Entry.comparingByKey())
                .forEach(e -> System.out.printf("   %-62s %3d번 · 합계 %,5d ms · 최대 %,4d ms%n", e.getKey(), e.getValue().getCount(), e.getValue().getSum(), e.getValue().getMax()));
    }

    // ───────────── ④ 가끔만 실패하는 테스트 ─────────────
    static final class Counter { private int n; void inc() { n++; } int get() { return n; } }
    static boolean naiveTest() throws Exception {                   // 흔한 모양의 테스트
        Counter c = new Counter();
        Thread a = new Thread(() -> { for (int i = 0; i < 1000; i++) c.inc(); });
        Thread b = new Thread(() -> { for (int i = 0; i < 1000; i++) c.inc(); });
        a.start(); b.start(); a.join(); b.join();
        return c.get() == 2000;
    }
    static boolean betterTest() throws Exception {                  // 출발 신호 + 많은 반복 + 코어보다 많은 스레드
        Counter c = new Counter();
        int threads = 8, per = 100_000;
        CountDownLatch go = new CountDownLatch(1);
        List<Thread> ts = new ArrayList<>();
        for (int t = 0; t < threads; t++) { Thread th = new Thread(() -> { try { go.await(); } catch (InterruptedException e) { } for (int i = 0; i < per; i++) c.inc(); }); ts.add(th); th.start(); }
        go.countDown();
        for (Thread t : ts) t.join();
        return c.get() == threads * per;
    }
    static void flakyTest() throws Exception {
        System.out.println("④ 경쟁 상태가 있는 Counter를 테스트하기 — 테스트를 200번씩 돌려 '버그를 잡은' 횟수");
        int naiveCaught = 0, betterCaught = 0;
        for (int i = 0; i < 200; i++) { if (!naiveTest()) naiveCaught++; if (!betterTest()) betterCaught++; }
        System.out.println("   스레드 2개 × 1,000번, 그냥 start:          버그를 잡음 " + naiveCaught + " / 200 (나머지는 '통과')");
        System.out.println("   스레드 8개 × 10만 번, 출발 신호(래치):       버그를 잡음 " + betterCaught + " / 200 (오래 돌린다고 더 잘 잡히지 않음 — JIT이 루프를 바꿔요)");
    }

    // ───────────── ⑤ jcstress 흉내: 결과 분포 세기 ─────────────
    static volatile int go, done;
    static void litmus() throws Exception {
        System.out.println("⑤ 리트머스 시험(jcstress 방식 흉내): 두 행위자가 x++을 한 번씩 — 64칸 × 2만 라운드 = 128만 번, 결과 x의 분포");
        for (int kind = 0; kind < 3; kind++) {
            final int k = kind;
            int rounds = 20_000, batch = 64;
            int[] xs = new int[batch];
            AtomicIntegerArray axs = new AtomicIntegerArray(batch);
            int[] outcomes = new int[3];
            go = 0; done = 0;
            Thread actor2 = new Thread(() -> {
                for (int r = 1; r <= rounds; r++) {
                    if (k == 2) { try { START.await(); } catch (Exception e) { } }
                    else while (go != r) Thread.onSpinWait();            // 바쁘게 기다리다 동시에 출발
                    for (int i = 0; i < batch; i++) { if (k == 1) axs.incrementAndGet(i); else xs[i]++; }
                    done = r;
                }
            });
            START = new CyclicBarrier(2);
            actor2.start();
            for (int r = 1; r <= rounds; r++) {
                if (k == 2) START.await(); else go = r;                  // 행위자 1 = main
                for (int i = 0; i < batch; i++) { if (k == 1) axs.incrementAndGet(i); else xs[i]++; }
                while (done != r) Thread.onSpinWait();
                for (int i = 0; i < batch; i++) { outcomes[k == 1 ? axs.get(i) : xs[i]]++; xs[i] = 0; axs.set(i, 0); }
            }
            actor2.join();
            String name = k == 0 ? "int x++, 바쁜 대기로 출발" : k == 1 ? "AtomicInteger, 바쁜 대기로 출발" : "int x++, CyclicBarrier로 출발";
            System.out.printf("   %-30s x=1: %,9d번 · x=2: %,9d번%s%n", name, outcomes[1], outcomes[2], k == 1 ? " (x=1은 FORBIDDEN — 한 번도 없음)" : outcomes[1] > 0 ? " ← 잃어버린 증가 잡힘" : " ← 못 잡음(출발이 어긋남)");
        }
        System.out.println("   (행위자를 재사용하고, 잠들지 않고 바쁘게 기다리다 동시에 출발하는 게 jcstress의 핵심 요령)");
    }
    static CyclicBarrier START;

    // ───────────── ⑥ 스레드 누수 찾기 ─────────────
    static final class LeakyClient {
        final ExecutorService pool = Executors.newFixedThreadPool(4);          // 닫지 않음
        String call() throws Exception { return pool.submit(() -> "ok").get(); }
    }
    static void threadLeak() throws Exception {
        System.out.println("⑥ 테스트 전후로 살아 있는 스레드 수 비교 — 닫지 않은 실행기 찾기");
        Set<Thread> before = Thread.getAllStackTraces().keySet();
        List<LeakyClient> made = new ArrayList<>();
        for (int i = 0; i < 25; i++) { LeakyClient c = new LeakyClient(); c.call(); made.add(c); }   // 요청마다 클라이언트를 새로 만들고 버린다고 치면
        sleep(100);
        Set<Thread> after = new HashSet<>(Thread.getAllStackTraces().keySet());
        after.removeAll(before);
        Map<String, Long> groups = after.stream().collect(Collectors.groupingBy(t -> t.getName().replaceAll("-\\d+", "-N"), TreeMap::new, Collectors.counting()));
        System.out.println("   LeakyClient 25번 생성·사용 후 새로 생긴 스레드 " + after.size() + "개: " + groups + " · 상태 " +
                after.stream().map(Thread::getState).distinct().toList());
        System.out.println("   (실행기는 GC 대상이 돼도 일꾼 스레드가 살아 있는 한 사라지지 않아요 — 이 스레드들은 데몬이 아니라 main이 끝나도 JVM이 안 끝나요)");
        made.forEach(c -> c.pool.shutdownNow());                      // 실습이 끝나도록 정리
    }
}
