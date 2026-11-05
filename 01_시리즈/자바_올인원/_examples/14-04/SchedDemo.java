import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 14-04 ScheduledExecutorService.
 *   java SchedDemo      → ①~⑧ 전부
 */
public class SchedDemo {
    static long T0;
    static long now() { return (System.nanoTime() - T0) / 1_000_000; }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    static void busy(long ms) { long until = System.nanoTime() + ms * 1_000_000; while (System.nanoTime() < until) { } }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        accuracy();
        rateVsDelay();
        catchUp();
        exceptionKills();
        sharedThread();
        timer();
        cancelLeak();
        shutdownPolicy();
        fjpSchedule();
    }

    // ───────────── ① 지연 정확도 ─────────────
    static void accuracy() throws Exception {
        System.out.println("① schedule(작업, 지연) — 요청한 지연 vs 실제 (각 20번 평균)");
        ScheduledExecutorService s = Executors.newScheduledThreadPool(1);
        for (long d : new long[] { 1, 10, 100 }) {
            double sum = 0, max = 0;
            for (int i = 0; i < 20; i++) {
                long t0 = System.nanoTime();
                double ms = s.schedule(() -> (System.nanoTime() - t0) / 1e6, d, TimeUnit.MILLISECONDS).get();
                sum += ms; max = Math.max(max, ms);
            }
            System.out.printf("   %3d ms 요청 → 평균 %.3f ms, 최대 %.3f ms%n", d, sum / 20, max);
        }
        s.shutdown();
    }

    // ───────────── ② fixedRate vs fixedDelay ─────────────
    static void rateVsDelay() throws Exception {
        System.out.println("② 주기 100 ms — 작업이 50 ms 걸릴 때 / 150 ms 걸릴 때, 처음 5번의 시작 시각(ms)");
        for (long work : new long[] { 50, 150 }) {
            for (int kind = 0; kind < 2; kind++) {
                ScheduledExecutorService s = Executors.newScheduledThreadPool(2);
                List<Long> starts = Collections.synchronizedList(new ArrayList<>());
                AtomicInteger concurrent = new AtomicInteger(), maxConc = new AtomicInteger();
                CountDownLatch five = new CountDownLatch(5);
                Runnable r = () -> {
                    int c = concurrent.incrementAndGet(); maxConc.accumulateAndGet(c, Math::max);
                    if (starts.size() < 5) starts.add(now());
                    busy(work);
                    concurrent.decrementAndGet();
                    five.countDown();
                };
                T0 = System.nanoTime();
                if (kind == 0) s.scheduleAtFixedRate(r, 0, 100, TimeUnit.MILLISECONDS);
                else s.scheduleWithFixedDelay(r, 0, 100, TimeUnit.MILLISECONDS);
                five.await();
                s.shutdownNow(); s.awaitTermination(1, TimeUnit.SECONDS);
                System.out.printf("   작업 %3d ms · %-22s 시작 %s · 동시에 돈 최대 %d개%n", work, kind == 0 ? "scheduleAtFixedRate" : "scheduleWithFixedDelay", starts, maxConc.get());
            }
        }
    }

    // ───────────── ③ 따라잡기 ─────────────
    static void catchUp() throws Exception {
        System.out.println("③ 주기 100 ms, 작업은 보통 10 ms인데 두 번째만 550 ms 걸림 — 처음 12번의 시작 시각(ms)");
        for (int kind = 0; kind < 2; kind++) {
            ScheduledExecutorService s = Executors.newScheduledThreadPool(1);
            List<Long> starts = Collections.synchronizedList(new ArrayList<>());
            CountDownLatch done = new CountDownLatch(12);
            AtomicInteger n = new AtomicInteger();
            Runnable r = () -> { int k = n.getAndIncrement(); if (k < 12) starts.add(now()); busy(k == 1 ? 550 : 10); done.countDown(); };
            T0 = System.nanoTime();
            if (kind == 0) s.scheduleAtFixedRate(r, 0, 100, TimeUnit.MILLISECONDS); else s.scheduleWithFixedDelay(r, 0, 100, TimeUnit.MILLISECONDS);
            done.await();
            s.shutdownNow();
            System.out.printf("   %-22s %s%n", kind == 0 ? "scheduleAtFixedRate" : "scheduleWithFixedDelay", starts);
        }
    }

    // ───────────── ④ 예외 하나가 주기를 멈춤 ─────────────
    static void exceptionKills() throws Exception {
        System.out.println("④ 주기 50 ms 작업이 세 번째 실행에서 예외 — 1초 동안 몇 번 실행되나");
        for (int kind = 0; kind < 2; kind++) {
            ScheduledExecutorService s = Executors.newScheduledThreadPool(1);
            AtomicInteger runs = new AtomicInteger();
            final int k = kind;
            Runnable body = () -> { if (runs.incrementAndGet() == 3) throw new IllegalStateException("일시적 오류"); };
            Runnable r = k == 0 ? body : () -> { try { body.run(); } catch (RuntimeException e) { System.out.println("      (잡아서 로그) " + e); } };
            ScheduledFuture<?> f = s.scheduleAtFixedRate(r, 0, 50, TimeUnit.MILLISECONDS);
            sleep(1000);
            String state = f.isDone() ? "isDone()=true" : "아직 예약됨";
            String cause = "";
            if (f.isDone()) { try { f.get(); } catch (ExecutionException e) { cause = " → get(): " + e.getCause(); } }
            System.out.printf("   %-30s 실행 %2d번 · %s%s%n", k == 0 ? "그대로 (예외가 밖으로)" : "작업 안에서 try/catch", runs.get(), state, cause);
            s.shutdownNow();
        }
    }

    // ───────────── ⑤ 스레드 1개를 나눠 쓰면 ─────────────
    static void sharedThread() throws Exception {
        System.out.println("⑤ 스레드 1개짜리 스케줄러에 '100 ms마다 하트비트'와 '가끔 400 ms 걸리는 정리 작업'");
        for (int threads : new int[] { 1, 2 }) {
            ScheduledExecutorService s = Executors.newScheduledThreadPool(threads);
            List<Long> beats = Collections.synchronizedList(new ArrayList<>());
            T0 = System.nanoTime();
            s.scheduleAtFixedRate(() -> beats.add(now()), 0, 100, TimeUnit.MILLISECONDS);
            s.scheduleAtFixedRate(() -> busy(400), 250, 1000, TimeUnit.MILLISECONDS);
            sleep(1000);
            s.shutdownNow();
            long maxGap = 0; for (int i = 1; i < beats.size(); i++) maxGap = Math.max(maxGap, beats.get(i) - beats.get(i - 1));
            System.out.printf("   스레드 %d개 → 하트비트 시각 %s · 가장 긴 간격 %d ms%n", threads, beats, maxGap);
        }
    }

    // ───────────── ⑥ java.util.Timer와 비교 ─────────────
    static void timer() throws Exception {
        System.out.println("⑥ java.util.Timer — 작업 하나가 예외를 던지면");
        Timer t = new Timer("legacy-timer");
        AtomicInteger a = new AtomicInteger(), b = new AtomicInteger();
        t.scheduleAtFixedRate(new TimerTask() { public void run() { a.incrementAndGet(); } }, 0, 50);
        t.schedule(new TimerTask() { public void run() { b.incrementAndGet(); throw new IllegalStateException("한 번 실패"); } }, 120);
        sleep(500);
        String after;
        try { t.schedule(new TimerTask() { public void run() { } }, 10); after = "새 작업 예약됨"; }
        catch (IllegalStateException e) { after = "새 작업 예약 → IllegalStateException: " + e.getMessage(); }
        System.out.printf("   50 ms 주기 작업은 500 ms 동안 %d번 실행 (예외가 120 ms에 난 뒤로 멈춤) · %s%n", a.get(), after);
    }

    // ───────────── ⑦ 취소한 작업이 큐에 남음 ─────────────
    static void cancelLeak() throws Exception {
        System.out.println("⑦ 1시간 뒤 실행할 작업 10만 개를 예약했다가 모두 cancel()");
        for (boolean remove : new boolean[] { false, true }) {
            ScheduledThreadPoolExecutor s = new ScheduledThreadPoolExecutor(1);
            s.setRemoveOnCancelPolicy(remove);
            List<ScheduledFuture<?>> fs = new ArrayList<>();
            for (int i = 0; i < 100_000; i++) { byte[] payload = new byte[256]; fs.add(s.schedule(() -> payload.length, 1, TimeUnit.HOURS)); }
            for (ScheduledFuture<?> f : fs) f.cancel(false);
            System.out.printf("   setRemoveOnCancelPolicy(%s) → 취소 뒤 큐에 남은 작업 %,d개%n", remove, s.getQueue().size());
            s.shutdownNow();
        }
    }

    // ───────────── ⑧ shutdown() 뒤의 예약 작업 ─────────────
    static void shutdownPolicy() throws Exception {
        System.out.println("⑧ 300 ms 뒤 한 번 할 작업 + 100 ms 주기 작업을 예약하고 50 ms에 shutdown()");
        ScheduledExecutorService s = Executors.newScheduledThreadPool(1);
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        T0 = System.nanoTime();
        s.schedule(() -> log.add("한 번 작업@" + now()), 300, TimeUnit.MILLISECONDS);
        s.scheduleAtFixedRate(() -> log.add("주기@" + now()), 0, 100, TimeUnit.MILLISECONDS);
        sleep(50);
        s.shutdown();
        boolean t = s.awaitTermination(2, TimeUnit.SECONDS);
        System.out.printf("   기록 %s · 종료 %s @%d ms%n", log, t, now());
    }

    // ───────────── ⑨ JDK 25: ForkJoinPool도 예약 실행 ─────────────
    static void fjpSchedule() throws Exception {
        System.out.println("⑨ JDK 25 — ForkJoinPool이 ScheduledExecutorService를 구현");
        ScheduledExecutorService ses = ForkJoinPool.commonPool();
        long t0 = System.nanoTime();
        String r = ses.schedule(() -> Thread.currentThread().getName(), 50, TimeUnit.MILLISECONDS).get();
        System.out.printf("   commonPool().schedule(50 ms) → %.0f ms 뒤 '%s'에서 실행%n", (System.nanoTime() - t0) / 1e6, r);
        ForkJoinPool pool = new ForkJoinPool(2);
        ForkJoinTask<String> slow = pool.submitWithTimeout(() -> { Thread.sleep(500); return "끝"; }, 100, TimeUnit.MILLISECONDS, null);
        try { System.out.println("   submitWithTimeout(500 ms 작업, 100 ms) → " + slow.get()); }
        catch (Exception e) { System.out.println("   submitWithTimeout(500 ms 작업, 100 ms) → " + e.getClass().getSimpleName() + (e.getCause() != null ? " / 원인 " + e.getCause().getClass().getSimpleName() : "")); }
        pool.shutdownNow();
    }
}
