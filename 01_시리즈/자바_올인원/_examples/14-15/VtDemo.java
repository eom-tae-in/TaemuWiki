import java.lang.management.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.*;

/**
 * 14-15 가상 스레드.
 *   java -Xmx3g VtDemo        → ①~⑦ 전부 (②는 자식 JVM을 띄워 메모리를 따로 재요)
 */
public class VtDemo {
    static long ms(long t0) { return (System.nanoTime() - t0) / 1_000_000; }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    static long rssKiB() {
        try { for (String l : Files.readAllLines(Path.of("/proc/self/status"))) if (l.startsWith("VmRSS:")) return Long.parseLong(l.replaceAll("\\D", "")); }
        catch (Exception e) { }
        return -1;
    }
    static long heapUsed() { for (int i = 0; i < 3; i++) System.gc(); return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }

    public static void main(String[] a) throws Exception {
        if (a.length == 3 && a[0].equals("many")) { many(a[1].equals("virtual"), Integer.parseInt(a[2])); return; }
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        basics();
        manyThreads();
        ioThroughput();
        cpuBound();
        mountUnmount();
        pingPong();
        stackDepth();
    }

    // ───────────── ① 기본 성질 ─────────────
    static void basics() throws Exception {
        System.out.println("① 가상 스레드의 성질");
        Thread v = Thread.ofVirtual().unstarted(() -> {});
        Thread p = new Thread(() -> {});
        System.out.println("   가상: isVirtual=" + v.isVirtual() + " · isDaemon=" + v.isDaemon() + " · 이름=\"" + v.getName() + "\" · 우선순위=" + v.getPriority()
                + " · 그룹=" + (v.getThreadGroup() == null ? "null(아직 시작 전)" : v.getThreadGroup().getName()));
        System.out.println("   플랫폼: isVirtual=" + p.isVirtual() + " · isDaemon=" + p.isDaemon() + " · 이름=\"" + p.getName() + "\"");
        v.setPriority(Thread.MAX_PRIORITY);
        String dm;
        try { v.setDaemon(false); dm = "됨"; } catch (IllegalArgumentException e) { dm = "IllegalArgumentException: " + e.getMessage(); }
        System.out.println("   가상 스레드에 setPriority(10) → 그대로 " + v.getPriority() + " · setDaemon(false) → " + dm);
        String[] inside = new String[2];
        Thread started = Thread.startVirtualThread(() -> { inside[0] = Thread.currentThread().getThreadGroup().getName(); inside[1] = Thread.currentThread().toString(); });
        started.join();
        System.out.println("   실행 중의 그룹: " + inside[0] + " · toString: " + inside[1] + " · 끝난 뒤 getThreadGroup() → " + started.getThreadGroup());
    }

    // ───────────── ② 많이 만들기 (자식 JVM) ─────────────
    static void many(boolean virtual, int n) throws Exception {
        long rss0 = rssKiB();
        CountDownLatch started = new CountDownLatch(n), release = new CountDownLatch(1);
        long t0 = System.nanoTime();
        List<Thread> ts = new ArrayList<>(n);
        try {
            for (int i = 0; i < n; i++) {
                Runnable r = () -> { started.countDown(); try { release.await(); } catch (InterruptedException e) { } };
                ts.add(virtual ? Thread.ofVirtual().start(r) : Thread.ofPlatform().start(r));
            }
            started.await();
        } catch (Throwable e) {
            System.out.println("실패 " + ts.size() + "개에서 " + e.getClass().getSimpleName() + ": " + e.getMessage());
            System.exit(0);
        }
        long startMs = ms(t0);
        long rss1 = rssKiB();
        long heap = heapUsed();
        release.countDown();
        for (Thread t : ts) t.join();
        System.out.printf("%,d개 모두 기다리는 상태까지 %,d ms · RSS 증가 %,d MiB · 힙 %,d MiB · 스레드 하나당 RSS %.1f KiB%n",
                n, startMs, (rss1 - rss0) / 1024, heap / 1048576, (rss1 - rss0) / (double) n);
    }
    static void manyThreads() throws Exception {
        System.out.println("② 스레드를 N개 만들어 모두 기다리게 하기 (새 JVM에서, RSS = 실제 쓰는 메모리)");
        String jbin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Object[][] cases = { { "platform", 10_000 }, { "virtual", 10_000 }, { "virtual", 1_000_000 }, { "platform", 40_000 } };
        for (Object[] c : cases) {
            Process p = new ProcessBuilder(jbin, "-Xmx3g", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "VtDemo", "many", (String) c[0], String.valueOf(c[1]))
                    .redirectErrorStream(true).start();
            List<String> out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up") && !l.isBlank()).toList();
            p.waitFor();
            System.out.printf("   %-8s %s%n", c[0].equals("virtual") ? "가상" : "플랫폼", out.isEmpty() ? "(출력 없음)" : out.get(out.size() - 1));
        }
    }

    // ───────────── ③ 기다리는 일 1만 개 ─────────────
    static void ioThroughput() throws Exception {
        System.out.println("③ 100 ms 기다리는 일(외부 호출 흉내) 1만 개");
        Object[][] cases = { { "고정 풀 200 스레드", 200 }, { "고정 풀 1,000 스레드", 1000 }, { "작업마다 가상 스레드", 0 } };
        for (Object[] c : cases) {
            int n = (int) c[1];
            long t0 = System.nanoTime();
            try (ExecutorService ex = n == 0 ? Executors.newVirtualThreadPerTaskExecutor() : Executors.newFixedThreadPool(n)) {
                for (int i = 0; i < 10_000; i++) ex.submit(() -> { sleep(100); return 1; });
            }
            long el = ms(t0);
            System.out.printf("   %-22s %,6d ms (초당 %,d건)%n", c[0], el, 10_000L * 1000 / el);
        }
    }

    // ───────────── ④ 계산만 하는 일 ─────────────
    static long burn() { long x = 0; for (int i = 0; i < 40_000_000; i++) x += (x ^ i) * 31 + 7; return x; }
    static void cpuBound() throws Exception {
        System.out.println("④ CPU만 쓰는 일 8개 (기다림 없음)");
        burn(); burn();
        for (int kind = 0; kind < 2; kind++) {
            long t0 = System.nanoTime();
            try (ExecutorService ex = kind == 0 ? Executors.newFixedThreadPool(2) : Executors.newVirtualThreadPerTaskExecutor()) {
                List<Future<Long>> fs = new ArrayList<>();
                for (int i = 0; i < 8; i++) fs.add(ex.submit(VtDemo::burn));
                for (Future<Long> f : fs) f.get();
            }
            System.out.printf("   %-24s %,5d ms%n", kind == 0 ? "고정 풀 2 스레드" : "작업마다 가상 스레드", ms(t0));
        }
    }

    // ───────────── ⑤ 마운트·언마운트 ─────────────
    static void mountUnmount() throws Exception {
        System.out.println("⑤ 가상 스레드가 잠들었다 깨면 운반 스레드가 바뀔 수 있어요");
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 4; i++) {
                final int me = i;
                ex.submit(() -> {
                    String before = carrier();
                    sleep(50);
                    String after = carrier();
                    log.add("   가상 스레드 " + me + ": " + before + " → sleep(50) → " + after + (before.equals(after) ? "" : "  (바뀜)"));
                });
            }
        }
        Collections.sort(log);
        log.forEach(System.out::println);
        System.out.println("   운반 스레드 풀(스케줄러)의 기본 크기 = 코어 수 " + Runtime.getRuntime().availableProcessors() + " (jdk.virtualThreadScheduler.parallelism)");
    }
    static String carrier() { String s = Thread.currentThread().toString(); return s.substring(s.indexOf('@') + 1); }

    // ───────────── ⑥ 차례 주고받기 비용 ─────────────
    static volatile int turn;
    static void pingPong() throws Exception {
        System.out.println("⑥ 두 스레드가 park/unpark로 차례를 20만 번 주고받기 — 한 번에 걸린 시간 (3번 중 가장 빠른 값)");
        for (int kind = 0; kind < 2; kind++) {
            long best = Long.MAX_VALUE;
            for (int rep = 0; rep < 3; rep++) {
                turn = 0;
                Thread[] p = new Thread[2];
                for (int side = 0; side < 2; side++) {
                    final int s = side;
                    Runnable r = () -> {
                        Thread other = p[1 - s];
                        for (int i = 0; i < 200_000; i++) {
                            while (turn != s) LockSupport.park();
                            turn = 1 - s;
                            LockSupport.unpark(other);
                        }
                    };
                    p[side] = kind == 0 ? Thread.ofPlatform().unstarted(r) : Thread.ofVirtual().unstarted(r);
                }
                long t0 = System.nanoTime(); p[0].start(); p[1].start(); p[0].join(); p[1].join();
                best = Math.min(best, System.nanoTime() - t0);
            }
            System.out.printf("   %-12s %.2f μs%n", kind == 0 ? "플랫폼 스레드" : "가상 스레드", best / 1e3 / 200_000);
        }
    }

    // ───────────── ⑦ 스택 깊이와 메모리 ─────────────
    static void deep(int d, CountDownLatch ready, CountDownLatch release) {
        if (d > 0) { deep(d - 1, ready, release); return; }
        ready.countDown();
        try { release.await(); } catch (InterruptedException e) { }
    }
    static void stackDepth() throws Exception {
        System.out.println("⑦ 기다리는 가상 스레드 10만 개 — 호출 깊이에 따른 힙 사용");
        for (int depth : new int[] { 1, 50, 200 }) {
            long h0 = heapUsed();
            CountDownLatch ready = new CountDownLatch(100_000), release = new CountDownLatch(1);
            List<Thread> ts = new ArrayList<>(100_000);
            for (int i = 0; i < 100_000; i++) ts.add(Thread.ofVirtual().start(() -> deep(depth, ready, release)));
            ready.await();
            long h1 = heapUsed();
            release.countDown();
            for (Thread t : ts) t.join();
            System.out.printf("   깊이 %3d: 힙 %,6.1f MiB 증가 → 가상 스레드 하나당 %,6.0f 바이트%n", depth, (h1 - h0) / 1048576.0, (h1 - h0) / 100_000.0);
        }
    }
}
