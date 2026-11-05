import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 14-03 ThreadPoolExecutor 해부.
 *   java -Xmx256m TpeDemo        → ①~⑦ 전부
 *   java TpeDemo 1               → ① 작업이 들어올 때마다 풀이 어떻게 변하나
 */
public class TpeDemo {
    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("child-fixed")) { childFixed(); return; }
        Set<String> only = new HashSet<>(Arrays.asList(a));
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개, 최대 힙 " + Runtime.getRuntime().maxMemory() / (1 << 20) + " MiB");
        if (only.isEmpty() || only.contains("1")) stepByStep();
        if (only.isEmpty() || only.contains("2")) unboundedQueue();
        if (only.isEmpty() || only.contains("3")) factoryPitfalls();
        if (only.isEmpty() || only.contains("4")) rejection();
        if (only.isEmpty() || only.contains("5")) keepAlive();
        if (only.isEmpty() || only.contains("6")) sizing();
    }

    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    static String state(ThreadPoolExecutor p) { return String.format("스레드 %d · 큐 %d", p.getPoolSize(), p.getQueue().size()); }

    // ───────────── ① 하나씩 넣어 보기 ─────────────
    static void stepByStep() throws Exception {
        System.out.println("① core 2 · max 4 · 큐 ArrayBlockingQueue(2) — 500 ms 작업을 하나씩 7개 넣기");
        ThreadPoolExecutor p = new ThreadPoolExecutor(2, 4, 10, TimeUnit.SECONDS, new ArrayBlockingQueue<>(2));
        List<String> startOrder = Collections.synchronizedList(new ArrayList<>());
        for (int i = 1; i <= 7; i++) {
            final int k = i;
            String r;
            try {
                p.execute(() -> { startOrder.add("작업" + k + "@" + Thread.currentThread().getName().replace("pool-1-", "")); sleep(500); });
                r = "받음";
            } catch (RejectedExecutionException e) { r = "거절 (RejectedExecutionException)"; }
            System.out.printf("   작업%d 넣음 → %-34s %s%n", k, r, state(p));
        }
        System.out.println("   toString(): " + p.toString().replaceAll(".*\\[", "["));
        p.shutdown(); p.awaitTermination(5, TimeUnit.SECONDS);
        System.out.println("   시작된 순서: " + startOrder);
        System.out.println("   가장 컸을 때 스레드 " + p.getLargestPoolSize() + "개, 끝난 작업 " + p.getCompletedTaskCount() + "개");
    }

    // ───────────── ② 크기 제한 없는 큐면 max는 쓰이지 않음 ─────────────
    static void unboundedQueue() throws Exception {
        System.out.println("② core 2 · max 10 · 큐 LinkedBlockingQueue() (크기 제한 없음) — 100 ms 작업 20개");
        ThreadPoolExecutor p = new ThreadPoolExecutor(2, 10, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
        long t0 = System.nanoTime();
        for (int i = 0; i < 20; i++) p.execute(() -> sleep(100));
        System.out.println("   20개 넣은 직후: " + state(p));
        p.shutdown(); p.awaitTermination(10, TimeUnit.SECONDS);
        System.out.printf("   다 끝나는 데 %.0f ms · 가장 컸을 때 스레드 %d개 (max 10은 한 번도 안 쓰임)%n", (System.nanoTime() - t0) / 1e6, p.getLargestPoolSize());
        ThreadPoolExecutor q = new ThreadPoolExecutor(2, 10, 10, TimeUnit.SECONDS, new ArrayBlockingQueue<>(2));
        t0 = System.nanoTime();
        int rejected = 0;
        for (int i = 0; i < 20; i++) { try { q.execute(() -> sleep(100)); } catch (RejectedExecutionException e) { rejected++; } }
        System.out.println("   비교: 큐를 ArrayBlockingQueue(2)로 → 넣은 직후 " + state(q) + ", 거절 " + rejected + "개");
        q.shutdown(); q.awaitTermination(10, TimeUnit.SECONDS);
        System.out.printf("   다 끝나는 데 %.0f ms · 가장 컸을 때 스레드 %d개%n", (System.nanoTime() - t0) / 1e6, q.getLargestPoolSize());
    }

    // ───────────── ③ Executors 팩터리의 함정 ─────────────
    static void factoryPitfalls() throws Exception {
        System.out.println("③ Executors 팩터리의 함정");
        // (가) newFixedThreadPool: 큐가 끝없이 쌓임 — 새 JVM(-Xmx128m)에서
        Process pr = new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-Xmx128m", "-cp", System.getProperty("java.class.path"), "TpeDemo", "child-fixed")
                .redirectErrorStream(true).start();
        String out = new String(pr.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked")).reduce("", (x, y) -> x + y).strip();
        pr.waitFor();
        System.out.println("   (가) newFixedThreadPool(2), 처리 10 ms · 작업마다 1 KiB, 쉬지 않고 제출 (-Xmx128m) → " + out);

        // (나) newCachedThreadPool: 스레드가 끝없이 늘어남
        ThreadPoolExecutor cached = (ThreadPoolExecutor) Executors.newCachedThreadPool();
        int before = ManagementFactory.getThreadMXBean().getThreadCount();
        CountDownLatch release = new CountDownLatch(1);
        for (int i = 0; i < 2000; i++) cached.execute(() -> { try { release.await(); } catch (InterruptedException e) { } });
        int peak = ManagementFactory.getThreadMXBean().getThreadCount();
        System.out.printf("   (나) newCachedThreadPool()에 막히는 작업 2,000개 → 풀 스레드 %,d개 (JVM 스레드 %d → %,d개)%n", cached.getPoolSize(), before, peak);
        release.countDown();
        cached.shutdown(); cached.awaitTermination(10, TimeUnit.SECONDS);
    }
    static void childFixed() {
        ThreadPoolExecutor fixed = (ThreadPoolExecutor) Executors.newFixedThreadPool(2);
        long t0 = System.nanoTime();
        int submitted = 0;
        long at1s = -1;
        try {
            while (true) {
                byte[] payload = new byte[1024];
                fixed.execute(() -> { sleep(10); payload[0] = 1; });
                submitted++;
                if (at1s < 0 && System.nanoTime() - t0 > 1_000_000_000L) at1s = fixed.getQueue().size();
                if (System.nanoTime() - t0 > 10_000_000_000L) break;
            }
            System.out.printf("10초 동안 OOM 없음, 큐 %,d개%n", fixed.getQueue().size());
        } catch (OutOfMemoryError e) {
            long ms = (System.nanoTime() - t0) / 1_000_000;
            int q = fixed.getQueue().size();
            fixed.getQueue().clear();                       // 먼저 메모리를 비워야 출력도 가능
            System.out.printf("%,d ms 만에 OutOfMemoryError — 그때까지 제출 %,d개, 큐에 %,d개 대기 (처리된 건 %,d개)%n", ms, submitted, q, fixed.getCompletedTaskCount());
        }
        fixed.shutdownNow();
        System.exit(0);
    }

    static long used() { for (int i = 0; i < 2; i++) System.gc(); return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }

    // ───────────── ④ 거절 정책 ─────────────
    static void rejection() throws Exception {
        System.out.println("④ core 1 · max 1 · 큐 1칸 — 200 ms 작업 5개를 연달아 넣기, 거절 정책별");
        Map<String, RejectedExecutionHandler> hs = new LinkedHashMap<>();
        hs.put("AbortPolicy (기본)", new ThreadPoolExecutor.AbortPolicy());
        hs.put("CallerRunsPolicy", new ThreadPoolExecutor.CallerRunsPolicy());
        hs.put("DiscardPolicy", new ThreadPoolExecutor.DiscardPolicy());
        hs.put("DiscardOldestPolicy", new ThreadPoolExecutor.DiscardOldestPolicy());
        for (var e : hs.entrySet()) {
            ThreadPoolExecutor p = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1), e.getValue());
            List<String> ran = Collections.synchronizedList(new ArrayList<>());
            int exc = 0;
            long t0 = System.nanoTime();
            for (int i = 1; i <= 5; i++) {
                final int k = i;
                try { p.execute(() -> { ran.add(k + "@" + (Thread.currentThread().getName().equals("main") ? "main" : "풀")); sleep(200); }); }
                catch (RejectedExecutionException ex) { exc++; }
            }
            double submitMs = (System.nanoTime() - t0) / 1e6;
            p.shutdown(); p.awaitTermination(5, TimeUnit.SECONDS);
            System.out.printf("   %-20s 실행된 작업 %-26s 예외 %d개 · 제출하는 데 %4.0f ms%n", e.getKey(), ran, exc, submitMs);
        }
    }

    // ───────────── ⑤ keepAlive ─────────────
    static void keepAlive() throws Exception {
        System.out.println("⑤ core 1 · max 4 · keepAlive 1초 · SynchronousQueue — 몰렸다가 한가해지면");
        ThreadPoolExecutor p = new ThreadPoolExecutor(1, 4, 1, TimeUnit.SECONDS, new SynchronousQueue<>());
        for (int i = 0; i < 4; i++) p.execute(() -> sleep(100));
        System.out.println("   작업 4개 넣은 직후: 스레드 " + p.getPoolSize());
        sleep(500);  System.out.println("   0.5초 뒤 (작업은 다 끝남): 스레드 " + p.getPoolSize());
        sleep(1200); System.out.println("   1.7초 뒤: 스레드 " + p.getPoolSize() + " (core까지 줄어듦)");
        p.allowCoreThreadTimeOut(true);
        sleep(1500); System.out.println("   allowCoreThreadTimeOut(true) 후 1.5초 뒤: 스레드 " + p.getPoolSize());
        p.shutdown();
    }

    // ───────────── ⑥ 풀 크기 정하기 ─────────────
    static void sizing() throws Exception {
        System.out.println("⑥ 작업 200개, 하나에 '90 ms 기다림 + 약 10 ms 계산' — 스레드 수별 걸린 시간 (2코어)");
        long calib = calibrate();
        for (int n : new int[] { 1, 2, 4, 8, 16, 20, 32, 64 }) {
            ExecutorService p = Executors.newFixedThreadPool(n);
            long t0 = System.nanoTime();
            List<Future<?>> fs = new ArrayList<>();
            for (int i = 0; i < 200; i++) fs.add(p.submit(() -> { sleep(90); spin(calib); }));
            for (Future<?> f : fs) f.get();
            double ms = (System.nanoTime() - t0) / 1e6;
            p.shutdown();
            System.out.printf("   스레드 %2d개 → %6.0f ms (작업 %.0f개/초)%n", n, ms, 200 / (ms / 1000));
        }
    }
    static volatile long sinkL;
    static void spin(long iters) { long x = 1; for (long i = 0; i < iters; i++) x = x * 31 + i; sinkL = x; }
    static long calibrate() {   // 약 10 ms 걸리는 반복 횟수 찾기
        long iters = 1_000_000;
        for (int r = 0; r < 5; r++) {
            long t0 = System.nanoTime(); spin(iters); long ns = System.nanoTime() - t0;
            iters = Math.max(1, iters * 10_000_000L / Math.max(1, ns));
        }
        return iters;
    }
}
