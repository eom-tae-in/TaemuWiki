import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 14-05 Future와 Callable.
 *   java FutureDemo      → ①~⑥ 전부
 */
public class FutureDemo {
    static long T0;
    static long now() { return (System.nanoTime() - T0) / 1_000_000; }
    static void sleep(long ms) throws InterruptedException { Thread.sleep(ms); }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version());
        callable();
        timeout();
        cancel();
        states();
        completionOrder();
        invokeAnyAll();
    }

    // ───────────── ① Callable: 값과 검사 예외 ─────────────
    static void callable() throws Exception {
        System.out.println("① Callable은 값을 돌려주고 검사 예외를 던질 수 있음");
        try (ExecutorService ex = Executors.newFixedThreadPool(2)) {
            Future<Integer> ok = ex.submit(() -> 6 * 7);
            Future<String> bad = ex.submit(() -> { throw new IOException("디스크 읽기 실패"); });
            Future<?> run = ex.submit(() -> { });                  // Runnable → Future<?>
            System.out.println("   ok.get() = " + ok.get() + " · run.get() = " + run.get());
            try { bad.get(); }
            catch (ExecutionException e) { System.out.println("   bad.get() → ExecutionException, getCause() = " + e.getCause()); }
        }
    }

    // ───────────── ② get(시간 제한) ─────────────
    static void timeout() throws Exception {
        System.out.println("② get(100 ms) — 작업은 500 ms 걸림");
        ExecutorService ex = Executors.newSingleThreadExecutor();
        AtomicBoolean finished = new AtomicBoolean();
        T0 = System.nanoTime();
        Future<String> f = ex.submit(() -> { sleep(500); finished.set(true); return "결과"; });
        try { f.get(100, TimeUnit.MILLISECONDS); }
        catch (TimeoutException e) { System.out.println("   " + now() + " ms: TimeoutException — 작업은? isDone=" + f.isDone()); }
        Thread.sleep(500);
        System.out.println("   " + now() + " ms: 작업이 끝까지 돌았나? " + finished.get() + " (시간 초과는 기다림만 그만둔 것)");
        ex.shutdown();
    }

    // ───────────── ③ cancel(false) vs cancel(true) ─────────────
    static void cancel() throws Exception {
        System.out.println("③ 실행 중인 작업(300 ms 잠든 뒤 '부작용')을 50 ms에 취소");
        for (int kind = 0; kind < 3; kind++) {
            ExecutorService ex = Executors.newSingleThreadExecutor();
            AtomicBoolean sideEffect = new AtomicBoolean();
            AtomicReference<String> how = new AtomicReference<>("정상");
            final int k = kind;
            Future<?> f = ex.submit(() -> {
                if (k == 2) { long until = System.nanoTime() + 300_000_000L; while (System.nanoTime() < until) { } }   // 인터럽트를 안 봄
                else { try { Thread.sleep(300); } catch (InterruptedException e) { how.set("InterruptedException"); return; } }
                sideEffect.set(true);
            });
            Thread.sleep(50);
            boolean r = f.cancel(k != 0);
            String get;
            try { f.get(); get = "값"; } catch (CancellationException e) { get = "CancellationException"; }
            ex.shutdown(); ex.awaitTermination(1, TimeUnit.SECONDS);
            System.out.printf("   %-34s cancel()=%s · isCancelled=%s · get() → %s · 작업 안: %s · 부작용 일어남? %s%n",
                    k == 0 ? "cancel(false)" : k == 1 ? "cancel(true)" : "cancel(true), 인터럽트를 안 보는 작업",
                    r, f.isCancelled(), get, how.get(), sideEffect.get());
        }
    }

    // ───────────── ④ state() · resultNow() · exceptionNow() (JDK 19) ─────────────
    static void states() throws Exception {
        System.out.println("④ Future.state() — JDK 19+");
        ExecutorService ex = Executors.newSingleThreadExecutor();
        Future<Integer> slow = ex.submit(() -> { sleep(200); return 1; });
        Future<Integer> waiting = ex.submit(() -> 2);
        Future<Integer> fail = ex.submit(() -> { throw new IllegalStateException("실패"); });
        System.out.println("   막 제출: slow=" + slow.state() + ", 큐에서 대기 중인 waiting=" + waiting.state());
        waiting.cancel(false);
        Thread.sleep(400);
        System.out.println("   400 ms 뒤: slow=" + slow.state() + "(resultNow=" + slow.resultNow() + "), waiting=" + waiting.state()
                + ", fail=" + fail.state() + "(exceptionNow=" + fail.exceptionNow() + ")");
        try { slow.exceptionNow(); } catch (IllegalStateException e) { System.out.println("   성공한 Future에 exceptionNow() → IllegalStateException: " + e.getMessage()); }
        ex.shutdown();
    }

    // ───────────── ⑤ 끝난 순서대로 받기 ─────────────
    static void completionOrder() throws Exception {
        System.out.println("⑤ 걸리는 시간이 500, 100, 300, 200, 400 ms인 작업 5개 — 결과를 받은 시각(ms)");
        long[] ds = { 500, 100, 300, 200, 400 };
        try (ExecutorService ex = Executors.newFixedThreadPool(5)) {
            T0 = System.nanoTime();
            List<Future<Long>> fs = new ArrayList<>();
            for (long d : ds) fs.add(ex.submit(() -> { sleep(d); return d; }));
            StringBuilder sb = new StringBuilder();
            for (Future<Long> f : fs) sb.append(f.get()).append("@").append(now()).append(" ");
            System.out.println("   제출 순서대로 get():       " + sb.toString().trim());

            ExecutorCompletionService<Long> cs = new ExecutorCompletionService<>(ex);
            T0 = System.nanoTime();
            for (long d : ds) cs.submit(() -> { sleep(d); return d; });
            sb.setLength(0);
            for (int i = 0; i < ds.length; i++) sb.append(cs.take().get()).append("@").append(now()).append(" ");
            System.out.println("   ExecutorCompletionService: " + sb.toString().trim());
        }
    }

    // ───────────── ⑥ invokeAny · invokeAll ─────────────
    static void invokeAnyAll() throws Exception {
        System.out.println("⑥ invokeAny / invokeAll(시간 제한)");
        try (ExecutorService ex = Executors.newFixedThreadPool(3)) {
            List<String> log = Collections.synchronizedList(new ArrayList<>());
            List<Callable<String>> tasks = List.of(
                    () -> { try { sleep(300); return "300ms 성공"; } catch (InterruptedException e) { log.add("300ms 작업 인터럽트됨"); throw e; } },
                    () -> { sleep(100); throw new IOException("100ms 실패"); },
                    () -> { sleep(200); return "200ms 성공"; });
            T0 = System.nanoTime();
            String any = ex.invokeAny(tasks);
            Thread.sleep(50);
            System.out.println("   invokeAny → \"" + any + "\" @" + (now() - 50) + " ms · 나머지: " + log);

            T0 = System.nanoTime();
            List<Future<String>> all = ex.invokeAll(List.of(() -> { sleep(100); return "A"; }, () -> { sleep(400); return "B"; }), 250, TimeUnit.MILLISECONDS);
            StringBuilder sb = new StringBuilder();
            for (Future<String> f : all) sb.append(f.state()).append(f.state() == Future.State.SUCCESS ? "(" + f.resultNow() + ")" : "").append(" ");
            System.out.println("   invokeAll(100 ms, 400 ms 작업; 제한 250 ms) → @" + now() + " ms: " + sb.toString().trim());
        }
    }
}
