import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;

/**
 * 14-06 CompletableFuture 완전 정복.
 *   java CfDemo        → ①~⑨ 전부
 */
public class CfDemo {
    static long T0;
    static long now() { return (System.nanoTime() - T0) / 1_000_000; }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new CompletionException(e); } }
    static String who() { Thread t = Thread.currentThread(); return t.isVirtual() ? "가상" : t.getName().replace("ForkJoinPool.commonPool-worker-", "공용풀-").replace("pool-", "p"); }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개, 공용 풀 병렬도 " + ForkJoinPool.getCommonPoolParallelism());
        pipeline();
        whichThread();
        exceptions();
        lostException();
        timeouts();
        cancelDemo();
        anyAll();
        blockingPool();
        bridge();
    }

    // ───────────── ① 이어 붙이기: thenCompose · thenCombine ─────────────
    record Order(int id, String addr) { }
    static Order findOrder(int id) { sleep(100); return new Order(id, "서울"); }
    static String shipping(String addr) { sleep(150); return addr + " 내일 도착"; }
    static int price(int id) { sleep(200); return 12_000; }

    static void pipeline() throws Exception {
        System.out.println("① 주문 조회(100 ms) → 그 주소로 배송 조회(150 ms) / 동시에 가격 조회(200 ms) → 합치기");
        try (ExecutorService io = Executors.newFixedThreadPool(4)) {
            T0 = System.nanoTime();
            Order o = findOrder(7); String s = shipping(o.addr()); int p = price(7);
            System.out.printf("   순서대로 직접 호출       → \"%s, %,d원\" @%d ms%n", s, p, now());

            T0 = System.nanoTime();
            CompletableFuture<String> ship = CompletableFuture.supplyAsync(() -> findOrder(7), io)
                    .thenCompose(order -> CompletableFuture.supplyAsync(() -> shipping(order.addr()), io));   // 결과로 다음 비동기 작업
            CompletableFuture<Integer> pr = CompletableFuture.supplyAsync(() -> price(7), io);
            String r = ship.thenCombine(pr, (sh, pp) -> String.format("%s, %,d원", sh, pp)).join();
            System.out.printf("   thenCompose + thenCombine → \"%s\" @%d ms%n", r, now());

            CompletableFuture<CompletableFuture<String>> nested = CompletableFuture.supplyAsync(() -> findOrder(7), io)
                    .thenApply(order -> CompletableFuture.supplyAsync(() -> shipping(order.addr()), io));
            System.out.println("   (thenApply로 이으면 타입이 CompletableFuture<CompletableFuture<String>> → join().join() = " + nested.join().join() + ")");
        }
    }

    // ───────────── ② 콜백은 어느 스레드에서? ─────────────
    static void whichThread() throws Exception {
        System.out.println("② thenApply의 함수는 어느 스레드에서 도나");
        try (ExecutorService io = Executors.newFixedThreadPool(2, r -> new Thread(r, "io-worker"))) {
            CompletableFuture<String> slow = CompletableFuture.supplyAsync(() -> { sleep(100); return "x"; }, io);
            CompletableFuture<String> before = slow.thenApply(x -> who());          // 아직 안 끝났을 때 붙임
            System.out.println("   (가) 앞 단계가 끝나기 전에 붙인 thenApply      → " + before.join() + " (앞 단계를 끝낸 스레드)");
            CompletableFuture<String> done = CompletableFuture.supplyAsync(() -> "x", io);
            done.join();
            System.out.println("   (나) 이미 끝난 단계에 붙인 thenApply          → " + done.thenApply(x -> who()).join() + " (붙인 스레드가 바로 실행)");
            System.out.println("   (다) thenApplyAsync (실행기 없음)            → " + done.thenApplyAsync(x -> who()).join());
            System.out.println("   (라) thenApplyAsync(함수, io)               → " + done.thenApplyAsync(x -> who(), io).join());
        }
    }

    // ───────────── ③ 예외 ─────────────
    static void exceptions() throws Exception {
        System.out.println("③ 예외가 흐르는 길");
        AtomicBoolean ranApply = new AtomicBoolean();
        CompletableFuture<Integer> f = CompletableFuture.<Integer>supplyAsync(() -> { throw new IllegalStateException("재고 없음"); })
                .thenApply(x -> { ranApply.set(true); return x + 1; });
        try { f.join(); } catch (CompletionException e) { System.out.println("   join() → CompletionException, 원인 " + e.getCause() + " · 중간의 thenApply 실행? " + ranApply.get()); }
        try { f.get(); } catch (ExecutionException e) { System.out.println("   get()  → ExecutionException, 원인 " + e.getCause()); }
        String[] seen = new String[1];
        int recovered = f.exceptionally(ex -> { seen[0] = ex.getClass().getSimpleName(); return -1; }).join();
        System.out.println("   exceptionally(ex → -1)            → " + recovered + " · 함수가 받은 ex의 타입: " + seen[0]);
        System.out.println("   handle((값, 예외) → …)             → " + f.handle((v, ex) -> ex == null ? "성공 " + v : "실패: " + ex.getCause().getMessage()).join());
        CompletableFuture<Integer> w = f.whenComplete((v, ex) -> System.out.println("   whenComplete가 본 예외: " + ex.getClass().getSimpleName() + " (결과는 바꾸지 않음)"));
        System.out.println("   whenComplete 뒤의 상태: " + w.state() + " · 다시 던진 예외: " + w.exceptionNow().getClass().getSimpleName());
        CompletableFuture<Integer> rec = f.exceptionallyCompose(ex -> CompletableFuture.supplyAsync(() -> 99));
        System.out.println("   exceptionallyCompose(→ 대체 비동기 조회) → " + rec.join());
    }

    // ───────────── ④ 아무도 join하지 않으면 ─────────────
    static void lostException() throws Exception {
        System.out.println("④ runAsync 안의 예외 — 아무도 결과를 보지 않으면");
        CompletableFuture<Void> fire = CompletableFuture.runAsync(() -> { throw new IllegalStateException("조용히 사라질 예외"); });
        Thread.sleep(100);
        System.out.println("   100 ms 뒤 화면에 찍힌 것: 없음 · 상태 " + fire.state() + " (꺼내 보기 전엔 아무도 모름)");
    }

    // ───────────── ⑤ 시간 제한 ─────────────
    static void timeouts() throws Exception {
        System.out.println("⑤ orTimeout / completeOnTimeout — 500 ms 걸리는 조회에 100 ms 제한");
        AtomicLong finishedAt = new AtomicLong(-1);
        T0 = System.nanoTime();
        long start = T0;
        CompletableFuture<String> slow = CompletableFuture.supplyAsync(() -> { sleep(500); finishedAt.set((System.nanoTime() - start) / 1_000_000); return "원래 값"; });
        try { slow.orTimeout(100, TimeUnit.MILLISECONDS).join(); }
        catch (CompletionException e) { System.out.println("   orTimeout → @" + now() + " ms " + e.getCause().getClass().getSimpleName()); }
        CompletableFuture<String> slow2 = CompletableFuture.supplyAsync(() -> { sleep(500); return "원래 값"; });
        T0 = System.nanoTime();
        System.out.println("   completeOnTimeout(\"기본값\") → @" + 0 + " ms 시작, 결과 \"" + slow2.completeOnTimeout("기본값", 100, TimeUnit.MILLISECONDS).join() + "\" @" + now() + " ms");
        Thread.sleep(600);
        System.out.println("   orTimeout이 끊은 원래 조회는? 시작부터 @" + finishedAt.get() + " ms에 끝까지 실행됨 (시간 제한이 조회를 멈추지 않음)");
    }

    // ───────────── ⑥ cancel(true)도 인터럽트하지 않음 ─────────────
    static void cancelDemo() throws Exception {
        System.out.println("⑥ cancel(true) — 실행 중인 supplyAsync를 50 ms에 취소");
        AtomicBoolean sideEffect = new AtomicBoolean(), interrupted = new AtomicBoolean();
        CompletableFuture<String> f = CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(300); } catch (InterruptedException e) { interrupted.set(true); return "중단"; }
            sideEffect.set(true); return "완료";
        });
        Thread.sleep(50);
        boolean c = f.cancel(true);
        Thread.sleep(400);
        System.out.printf("   cancel(true)=%s · isCancelled=%s · 작업이 인터럽트 받음? %s · 부작용 일어남? %s%n", c, f.isCancelled(), interrupted.get(), sideEffect.get());
    }

    // ───────────── ⑦ allOf · anyOf ─────────────
    static void anyAll() throws Exception {
        System.out.println("⑦ 서버 5곳에 같은 질문 (300, 120, 250, 80, 400 ms)");
        long[] ds = { 300, 120, 250, 80, 400 };
        try (ExecutorService io = Executors.newFixedThreadPool(5)) {
            T0 = System.nanoTime();
            List<CompletableFuture<String>> fs = new ArrayList<>();
            for (int i = 0; i < ds.length; i++) { final int k = i; fs.add(CompletableFuture.supplyAsync(() -> { sleep(ds[k]); return "서버" + k; }, io)); }
            Object first = CompletableFuture.anyOf(fs.toArray(CompletableFuture[]::new)).join();
            System.out.println("   anyOf → " + first + " @" + now() + " ms (Object 타입으로 옴)");
            List<String> all = CompletableFuture.allOf(fs.toArray(CompletableFuture[]::new))
                    .thenApply(v -> fs.stream().map(CompletableFuture::join).toList()).join();   // allOf는 Void
            System.out.println("   allOf → " + all + " @" + now() + " ms");
        }
    }

    // ───────────── ⑧ 막히는 작업과 기본 풀 ─────────────
    static void blockingPool() throws Exception {
        System.out.println("⑧ 100 ms 막히는 조회 20개 — 실행기에 따라");
        for (int kind = 0; kind < 3; kind++) {
            ExecutorService ex = kind == 1 ? Executors.newFixedThreadPool(20) : kind == 2 ? Executors.newVirtualThreadPerTaskExecutor() : null;
            T0 = System.nanoTime();
            List<CompletableFuture<Integer>> fs = IntStream.range(0, 20).mapToObj(i -> ex == null
                    ? CompletableFuture.supplyAsync(() -> { sleep(100); return i; })
                    : CompletableFuture.supplyAsync(() -> { sleep(100); return i; }, ex)).toList();
            fs.forEach(CompletableFuture::join);
            System.out.printf("   %-38s %5d ms%n", kind == 0 ? "supplyAsync(작업) — 기본(공용 풀)" : kind == 1 ? "supplyAsync(작업, 스레드 20개 풀)" : "supplyAsync(작업, 가상 스레드 실행기)", now());
            if (ex != null) ex.shutdown();
        }
    }

    // ───────────── ⑨ 콜백 API를 CompletableFuture로 ─────────────
    interface LegacyClient { void fetch(String key, java.util.function.Consumer<String> onOk, java.util.function.Consumer<Throwable> onErr); }

    static void bridge() throws Exception {
        System.out.println("⑨ 콜백 API를 CompletableFuture로 감싸기 (new + complete)");
        LegacyClient client = (key, ok, err) -> new Thread(() -> { sleep(50); if (key.isEmpty()) err.accept(new IOException("빈 키")); else ok.accept(key.toUpperCase()); }, "legacy-callback").start();
        java.util.function.Function<String, CompletableFuture<String>> fetch = key -> {
            CompletableFuture<String> cf = new CompletableFuture<>();
            client.fetch(key, cf::complete, cf::completeExceptionally);
            return cf;
        };
        System.out.println("   fetch(\"hello\").thenApply(…) → " + fetch.apply("hello").thenApply(s -> s + "!@" + who()).join());
        System.out.println("   fetch(\"\") → " + fetch.apply("").handle((v, ex) -> "실패 " + ex).join());
    }
}
