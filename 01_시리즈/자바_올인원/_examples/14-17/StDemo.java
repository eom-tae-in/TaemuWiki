import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.HotSpotDiagnosticMXBean.ThreadDumpFormat;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.StructuredTaskScope.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;

/**
 * 14-17 구조적 동시성 — JDK 25의 다섯 번째 미리보기(JEP 505) API.
 *   javac --release 25 --enable-preview -d out StDemo.java
 *   java --enable-preview -cp out StDemo
 */
public class StDemo {
    static long t0;
    static long now() { return (System.nanoTime() - t0) / 1_000_000; }
    static void sleep(long ms) throws InterruptedException { Thread.sleep(ms); }

    static final AtomicInteger STILL_RUNNING = new AtomicInteger();
    static String findUser() throws InterruptedException {
        STILL_RUNNING.incrementAndGet();
        try { sleep(300); return "user-42"; } finally { STILL_RUNNING.decrementAndGet(); }
    }
    static String fetchOrder() throws InterruptedException { sleep(30); throw new IllegalStateException("주문 서비스 503"); }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        unstructured();
        structured();
        joiners();
        timeout();
        rules();
        scopedValue();
        dump();
        customJoiner();
    }

    // ───────────── ① 구조 없는 동시성 ─────────────
    static void unstructured() throws Exception {
        System.out.println("① ExecutorService + Future: 사용자(300 ms)와 주문(30 ms에 실패)을 동시에");
        t0 = System.nanoTime();
        try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<String> user = ex.submit(StDemo::findUser);
            Future<String> order = ex.submit(StDemo::fetchOrder);
            try {
                String u = user.get();                 // 순서대로 기다리면 300 ms 뒤에야
                String o = order.get();
                System.out.println("   " + u + o);
            } catch (ExecutionException e) {
                System.out.println("   " + now() + " ms에 실패를 알게 됨: " + e.getCause().getMessage() + " (주문은 30 ms에 이미 실패)");
            }
        }
        System.out.println("   한쪽이 실패했다고 다른 쪽이 멈추지는 않아요 — 실패를 알기 전에 사용자 조회는 끝까지 돌았어요");
        t0 = System.nanoTime();
        ExecutorService ex2 = Executors.newVirtualThreadPerTaskExecutor();
        Future<String> user2 = ex2.submit(StDemo::findUser);
        Future<String> order2 = ex2.submit(StDemo::fetchOrder);
        try { order2.get(); } catch (ExecutionException e) { System.out.println("   주문부터 기다리면 " + now() + " ms에 실패를 알지만 → 그 순간 사용자 조회는? 실행 중 " + STILL_RUNNING.get() + "개 (아무도 취소 안 함)"); }
        Thread.sleep(320);
        System.out.println("   " + now() + " ms: 버려진 사용자 조회가 결과를 냈지만 아무도 안 읽음 · isDone=" + user2.isDone());
        ex2.close();
    }

    // ───────────── ② 구조적 동시성 ─────────────
    static void structured() throws Exception {
        System.out.println("② StructuredTaskScope.open() — 같은 일을 범위 안에서");
        t0 = System.nanoTime();
        AtomicBoolean userInterrupted = new AtomicBoolean();
        try (var scope = StructuredTaskScope.open()) {
            Subtask<String> user = scope.fork(() -> {
                try { return findUser(); } catch (InterruptedException e) { userInterrupted.set(true); throw e; }
            });
            Subtask<String> order = scope.fork(StDemo::fetchOrder);
            scope.join();
            System.out.println("   " + user.get() + order.get());
        } catch (FailedException e) {
            System.out.println("   " + now() + " ms에 FailedException · 원인: " + e.getCause().getClass().getSimpleName() + ": " + e.getCause().getMessage());
        }
        System.out.println("   사용자 조회는? 인터럽트로 취소됨=" + userInterrupted.get() + " · 범위를 나온 뒤 실행 중 " + STILL_RUNNING.get() + "개");
    }

    // ───────────── ③ Joiner 고르기 ─────────────
    static Callable<String> task(String name, long ms, boolean fail) {
        return () -> { sleep(ms); if (fail) throw new IllegalStateException(name + " 실패"); return name; };
    }
    static void joiners() throws Exception {
        System.out.println("③ Joiner — 언제 끝내고 무엇을 돌려줄지");
        t0 = System.nanoTime();
        try (var scope = StructuredTaskScope.open(Joiner.<String>anySuccessfulResultOrThrow())) {
            scope.fork(task("A-서버(200 ms)", 200, false));
            scope.fork(task("B-서버(50 ms)", 50, false));
            scope.fork(task("C-서버(10 ms, 실패)", 10, true));
            System.out.println("   anySuccessfulResultOrThrow: " + scope.join() + " · " + now() + " ms (가장 빠른 성공, 나머지는 취소)");
        }
        t0 = System.nanoTime();
        try (var scope = StructuredTaskScope.open(Joiner.<String>allSuccessfulOrThrow())) {
            scope.fork(task("가격", 80, false));
            scope.fork(task("재고", 40, false));
            scope.fork(task("배송", 60, false));
            List<String> all = scope.join().map(Subtask::get).toList();
            System.out.println("   allSuccessfulOrThrow: " + all + " · " + now() + " ms (모두 성공해야, fork 순서대로)");
        }
        t0 = System.nanoTime();
        try (var scope = StructuredTaskScope.open(Joiner.<String>awaitAll())) {
            Subtask<String> s1 = scope.fork(task("추천", 30, false));
            Subtask<String> s2 = scope.fork(task("광고", 20, true));
            Subtask<String> s3 = scope.fork(task("리뷰", 50, false));
            scope.join();
            System.out.println("   awaitAll: 추천=" + s1.state() + " 광고=" + s2.state() + "(" + s2.exception().getMessage() + ") 리뷰=" + s3.state() + " · " + now() + " ms (실패해도 다 기다림, 직접 확인)");
        }
        t0 = System.nanoTime();
        try (var scope = StructuredTaskScope.open(Joiner.<String>allUntil(s -> s.state() == Subtask.State.SUCCESS && s.get().startsWith("캐시")))) {
            scope.fork(task("DB", 300, false));
            scope.fork(task("캐시", 40, false));
            String got = scope.join().filter(s -> s.state() == Subtask.State.SUCCESS).map(Subtask::get).collect(Collectors.joining(","));
            System.out.println("   allUntil(캐시 성공이면 끝): 성공한 것 [" + got + "] · " + now() + " ms (DB는 취소)");
        }
    }

    // ───────────── ④ 시간 제한 ─────────────
    static void timeout() throws Exception {
        System.out.println("④ 범위 전체에 시간 제한");
        t0 = System.nanoTime();
        AtomicInteger cancelled = new AtomicInteger();
        try (var scope = StructuredTaskScope.open(Joiner.<String>allSuccessfulOrThrow(), cf -> cf.withTimeout(Duration.ofMillis(100)))) {
            for (long ms : new long[] { 50, 150, 400 }) scope.fork(() -> { try { sleep(ms); return "ok"; } catch (InterruptedException e) { cancelled.incrementAndGet(); throw e; } });
            scope.join();
        } catch (StructuredTaskScope.TimeoutException e) {
            System.out.println("   withTimeout(100 ms) → " + now() + " ms에 TimeoutException · 취소된 하위 작업 " + cancelled.get() + "개");
        }
    }

    // ───────────── ⑤ 구조 규칙 ─────────────
    static void rules() throws Exception {
        System.out.println("⑤ 구조를 깨려 하면");
        try (var scope = StructuredTaskScope.open()) {
            Subtask<String> s = scope.fork(() -> "x");
            try { s.get(); } catch (IllegalStateException e) { System.out.println("   join() 전에 subtask.get() → IllegalStateException"); }
            Thread other = Thread.ofPlatform().start(() -> {
                try { scope.fork(() -> "y"); } catch (WrongThreadException e) { System.out.println("   범위를 연 스레드가 아닌 곳에서 fork → WrongThreadException"); }
            });
            other.join();
            scope.join();
        }
        try {
            var outer = StructuredTaskScope.open();
            var inner = StructuredTaskScope.open();
            outer.close();                 // 안쪽보다 먼저 닫기
            inner.close();
        } catch (StructureViolationException e) {
            System.out.println("   안쪽 범위보다 바깥 범위를 먼저 닫음 → StructureViolationException");
        }
        var forgot = StructuredTaskScope.open();
        forgot.fork(() -> "z");
        try { forgot.close(); } catch (IllegalStateException e) { System.out.println("   join() 없이 close() → IllegalStateException (하위 작업은 취소·정리됨)"); }
    }

    // ───────────── ⑥ ScopedValue 물려주기 ─────────────
    static final ScopedValue<String> REQUEST_ID = ScopedValue.newInstance();
    static void scopedValue() throws Exception {
        System.out.println("⑥ ScopedValue는 하위 작업에 그대로 보여요");
        ScopedValue.where(REQUEST_ID, "req-7").call(() -> {
            try (var scope = StructuredTaskScope.open(Joiner.<String>allSuccessfulOrThrow())) {
                scope.fork(() -> "하위1:" + REQUEST_ID.get());
                scope.fork(() -> "하위2:" + REQUEST_ID.orElse("없음"));
                System.out.println("   " + scope.join().map(Subtask::get).toList());
            }
            try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
                System.out.println("   (비교) 그냥 실행기에 맡긴 작업: " + ex.submit(() -> REQUEST_ID.orElse("없음")).get());
            }
            return null;
        });
    }

    // ───────────── ⑦ 스레드 덤프 ─────────────
    static void dump() throws Exception {
        System.out.println("⑦ JSON 스레드 덤프에 범위가 묶음으로 보여요");
        CountDownLatch go = new CountDownLatch(1);
        Path f = Files.createTempDirectory("st").resolve("dump.json");
        try (var scope = StructuredTaskScope.open(Joiner.awaitAll(), cf -> cf.withName("주문-조회"))) {
            for (int i = 0; i < 3; i++) scope.fork(() -> { go.await(); return null; });
            Thread.sleep(50);
            ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).dumpThreads(f.toString(), ThreadDumpFormat.JSON);
            go.countDown();
            scope.join();
        }
        String json = Files.readString(f);
        int at = json.indexOf("\"container\": \"주문-조회");
        String head = at < 0 ? "(못 찾음)" : json.substring(at, json.indexOf('\n', at));
        int parentAt = json.indexOf("\"parent\"", at);
        String parent = parentAt < 0 ? "" : json.substring(parentAt, json.indexOf('\n', parentAt)).trim();
        long threadsInScope = at < 0 ? 0 : json.substring(at, json.indexOf("\"threadCount\"", at) + 30).chars().filter(c -> c == '{').count();
        int tc = json.indexOf("\"threadCount\"", at);
        System.out.println("   " + head.trim() + " · " + parent + " · " + json.substring(tc, json.indexOf('\n', tc)).trim());
    }

    // ───────────── ⑧ 직접 만든 Joiner ─────────────
    /** 성공이 n개 모이면 나머지를 취소하고 그 n개를 돌려줘요 */
    static <T> Joiner<T, List<T>> firstN(int n) {
        return new Joiner<>() {
            final Queue<T> results = new ConcurrentLinkedQueue<>();
            final AtomicInteger count = new AtomicInteger();
            @Override public boolean onComplete(Subtask<? extends T> s) {
                if (s.state() == Subtask.State.SUCCESS && count.incrementAndGet() <= n) results.add(s.get());
                return count.get() >= n;                       // true = 범위를 취소(나머지 중단)
            }
            @Override public List<T> result() { return List.copyOf(results).subList(0, Math.min(n, results.size())); }
        };
    }
    static void customJoiner() throws Exception {
        System.out.println("⑧ 직접 만든 Joiner — 복제 서버 5곳 중 먼저 온 2개만");
        t0 = System.nanoTime();
        AtomicInteger cancelled = new AtomicInteger();
        try (var scope = StructuredTaskScope.open(StDemo.<String>firstN(2))) {
            long[] delays = { 120, 30, 200, 60, 90 };
            for (int i = 0; i < delays.length; i++) {
                final int id = i; final long d = delays[i];
                scope.fork(() -> { try { sleep(d); return "서버" + id + "(" + d + "ms)"; } catch (InterruptedException e) { cancelled.incrementAndGet(); throw e; } });
            }
            System.out.println("   결과 " + scope.join() + " · " + now() + " ms · 취소된 하위 작업 " + cancelled.get() + "개");
        }
    }
}
