import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 14-02 Executor와 ExecutorService.
 *   java ExecDemo       → ①~⑥ 전부
 */
public class ExecDemo {
    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("child")) { child(a[1]); return; }
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        executors();
        lifecycle();
        jvmExit();
        closeDemo();
        exceptions();
        threadCost();
    }

    static String who() { Thread t = Thread.currentThread(); return t.isVirtual() ? "가상#" + t.threadId() : t.getName(); }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    // ───────────── ① Executor 하나, 구현 셋 ─────────────
    static void executors() throws Exception {
        System.out.println("① Executor는 execute(Runnable) 하나뿐 — 어디서 실행할지는 구현이 정함");
        Executor direct = Runnable::run;                                   // 부른 스레드에서 바로
        Executor perTask = r -> new Thread(r).start();                     // 작업마다 새 스레드
        ExecutorService pool = Executors.newFixedThreadPool(2);            // 스레드 2개를 재사용
        ExecutorService virt = Executors.newVirtualThreadPerTaskExecutor();
        for (var e : List.of(Map.entry("Runnable::run", direct), Map.entry("r -> new Thread(r).start()", perTask),
                             Map.entry("newFixedThreadPool(2)", (Executor) pool), Map.entry("newVirtualThreadPerTaskExecutor", (Executor) virt))) {
            Set<String> names = ConcurrentHashMap.newKeySet();
            CountDownLatch done = new CountDownLatch(4);
            for (int i = 0; i < 4; i++) e.getValue().execute(() -> { names.add(who()); done.countDown(); });
            done.await();
            System.out.printf("   %-34s 작업 4개를 실행한 스레드 %d개: %s%n", e.getKey(), names.size(), new TreeSet<>(names));
        }
        pool.shutdown(); virt.shutdown();
    }

    // ───────────── ② 생명주기 ─────────────
    static void lifecycle() throws Exception {
        System.out.println("② shutdown()과 shutdownNow() — 스레드 1개, 300 ms 작업 하나 실행 중 + 2개 대기 중");
        for (int kind = 0; kind < 2; kind++) {
            ExecutorService ex = Executors.newSingleThreadExecutor();
            AtomicInteger finished = new AtomicInteger();
            List<String> log = Collections.synchronizedList(new ArrayList<>());
            for (int i = 0; i < 3; i++) {
                final int k = i;
                ex.submit(() -> {
                    try { Thread.sleep(300); finished.incrementAndGet(); log.add("작업" + k + " 끝"); }
                    catch (InterruptedException e) { log.add("작업" + k + " 인터럽트"); }
                });
            }
            sleep(50);
            long t0 = System.nanoTime();
            String r;
            if (kind == 0) { ex.shutdown(); r = "shutdown()"; }
            else { List<Runnable> pending = ex.shutdownNow(); r = "shutdownNow() → 돌려받은 대기 작업 " + pending.size() + "개"; }
            String rejected;
            try { ex.submit(() -> { }); rejected = "받아들임"; } catch (RejectedExecutionException e) { rejected = "RejectedExecutionException"; }
            boolean term = ex.awaitTermination(5, TimeUnit.SECONDS);
            System.out.printf("   %-44s 새 작업 제출 → %s · 종료까지 %4.0f ms(%s) · 끝난 작업 %d개 %s%n",
                    r, rejected, (System.nanoTime() - t0) / 1e6, term, finished.get(), log);
        }
        // 인터럽트를 무시하는 작업
        ExecutorService ex = Executors.newSingleThreadExecutor();
        ex.submit(() -> { long until = System.nanoTime() + 1_000_000_000L; while (System.nanoTime() < until) { } });
        sleep(50);
        ex.shutdownNow();
        boolean in200 = ex.awaitTermination(200, TimeUnit.MILLISECONDS);
        boolean in2s = ex.awaitTermination(2, TimeUnit.SECONDS);
        System.out.printf("   인터럽트를 무시하는 1초짜리 작업에 shutdownNow() → 200 ms 안에 종료? %s · 2초 안에? %s%n", in200, in2s);
    }

    // ───────────── ③ 풀을 닫지 않으면 JVM이 끝나지 않음 ─────────────
    static void jvmExit() throws Exception {
        System.out.println("③ main이 작업 하나를 맡기고 끝남 — JVM이 끝나는 데 걸린 시간 (최대 4초 기다림)");
        for (String mode : List.of("fixed-noshutdown", "fixed-shutdown", "cached-noshutdown", "virtual-noshutdown")) {
            long t0 = System.nanoTime();
            Process p = new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "ExecDemo", "child", mode)
                    .redirectErrorStream(true).start();
            boolean exited = p.waitFor(4, TimeUnit.SECONDS);
            if (!exited) p.destroyForcibly().waitFor();
            System.out.printf("   %-22s → %s%n", mode, exited ? String.format("%.0f ms 만에 종료", (System.nanoTime() - t0) / 1e6) : "4초 뒤에도 살아 있음 (강제 종료)");
        }
    }

    static void child(String mode) throws Exception {
        ExecutorService ex = switch (mode) {
            case "cached-noshutdown" -> Executors.newCachedThreadPool();
            case "virtual-noshutdown" -> Executors.newVirtualThreadPerTaskExecutor();
            default -> Executors.newFixedThreadPool(2);
        };
        ex.submit(() -> sleep(100));
        if (mode.equals("fixed-shutdown")) ex.shutdown();
        // main은 여기서 끝남
    }

    // ───────────── ④ close() (JDK 19) ─────────────
    static void closeDemo() throws Exception {
        System.out.println("④ try-with-resources로 ExecutorService 닫기 (JDK 19+)");
        long t0 = System.nanoTime();
        AtomicInteger done = new AtomicInteger();
        try (ExecutorService ex = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 4; i++) ex.submit(() -> { sleep(200); done.incrementAndGet(); });
        }   // ← 여기서 close(): shutdown + 모두 끝날 때까지 기다림
        System.out.printf("   블록을 나온 시점: %.0f ms, 끝난 작업 %d개 (스레드 2개 × 200 ms 작업 4개)%n", (System.nanoTime() - t0) / 1e6, done.get());

        t0 = System.nanoTime();
        try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 10_000; i++) ex.submit(() -> sleep(200));
        }
        System.out.printf("   가상 스레드 실행기에 200 ms 작업 1만 개 → 블록을 나온 시점 %.0f ms%n", (System.nanoTime() - t0) / 1e6);

        ForkJoinPool.commonPool().close();
        System.out.println("   ForkJoinPool.commonPool().close() 뒤 isShutdown() = " + ForkJoinPool.commonPool().isShutdown() + " (공용 풀은 닫히지 않음)");
    }

    // ───────────── ⑤ 예외: execute vs submit ─────────────
    static void exceptions() throws Exception {
        System.out.println("⑤ 작업 안에서 예외 — execute()와 submit()의 차이 (스레드 1개짜리 풀, 작업 3개 중 가운데가 실패)");
        for (int kind = 0; kind < 2; kind++) {
            ThreadFactory tf = new ThreadFactory() {
                final AtomicInteger n = new AtomicInteger();
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "worker-" + n.incrementAndGet());
                    t.setUncaughtExceptionHandler((th, e) -> System.out.println("      [잡히지 않은 예외] " + th.getName() + ": " + e));
                    return t;
                }
            };
            ExecutorService ex = Executors.newSingleThreadExecutor(tf);
            List<String> ran = Collections.synchronizedList(new ArrayList<>());
            Future<?> failed = null;
            for (int i = 0; i < 3; i++) {
                final int k = i;
                Runnable r = () -> { ran.add("작업" + k + "@" + who()); if (k == 1) throw new IllegalStateException("작업1 실패"); };
                if (kind == 0) ex.execute(r); else { Future<?> f = ex.submit(r); if (k == 1) failed = f; }
            }
            ex.shutdown(); ex.awaitTermination(2, TimeUnit.SECONDS);
            System.out.printf("   %-10s 실행 기록 %s%n", kind == 0 ? "execute()" : "submit()", ran);
            if (failed != null) {
                try { failed.get(); } catch (ExecutionException e) { System.out.println("      get()을 불러야 보임 → ExecutionException, 원인 " + e.getCause()); }
            }
        }
    }

    // ───────────── ⑥ 스레드 재사용의 효과 ─────────────
    static void threadCost() throws Exception {
        System.out.println("⑥ 아주 짧은 작업 10만 개 — 작업마다 새 스레드 vs 스레드 2개 풀 vs 가상 스레드");
        int N = 100_000;
        long t0 = System.nanoTime();
        CountDownLatch l1 = new CountDownLatch(N);
        for (int i = 0; i < N; i++) new Thread(l1::countDown).start();
        l1.await();
        System.out.printf("   작업마다 new Thread().start()   %6.0f ms%n", (System.nanoTime() - t0) / 1e6);
        t0 = System.nanoTime();
        try (ExecutorService ex = Executors.newFixedThreadPool(2)) {
            CountDownLatch l2 = new CountDownLatch(N);
            for (int i = 0; i < N; i++) ex.execute(l2::countDown);
            l2.await();
        }
        System.out.printf("   newFixedThreadPool(2)          %6.0f ms%n", (System.nanoTime() - t0) / 1e6);
        t0 = System.nanoTime();
        try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
            CountDownLatch l3 = new CountDownLatch(N);
            for (int i = 0; i < N; i++) ex.execute(l3::countDown);
            l3.await();
        }
        System.out.printf("   newVirtualThreadPerTaskExecutor %6.0f ms%n", (System.nanoTime() - t0) / 1e6);
    }
}
