import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.StructuredTaskScope.*;
import java.util.concurrent.atomic.*;

/**
 * 14-18 Scoped Values (JDK 25 정식, JEP 506). ⑤만 구조적 동시성(미리보기)을 써요.
 *   javac --release 25 --enable-preview -d out ScopedDemo.java
 *   java --enable-preview -cp out ScopedDemo
 */
public class ScopedDemo {
    static final ScopedValue<String> USER = ScopedValue.newInstance();
    static final ScopedValue<String> TRACE = ScopedValue.newInstance();
    static final ThreadLocal<String> TL_USER = new ThreadLocal<>();

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        basics();
        rebinding();
        inheritance();
        bindingCost();
        manyValues();
        inheritMemory();
        mutableInside();
    }

    // ───────────── ① 기본 ─────────────
    static String deep(int d) { return d == 0 ? USER.get() : deep(d - 1); }
    static void basics() throws Exception {
        System.out.println("① 묶고(where) → 실행(run/call) → 어디서든 읽기(get)");
        System.out.println("   범위 밖: isBound=" + USER.isBound() + " · orElse(\"손님\")=" + USER.orElse("손님"));
        try { USER.get(); } catch (NoSuchElementException e) { System.out.println("   범위 밖 get() → NoSuchElementException"); }
        try { USER.orElse(null); } catch (NullPointerException e) { System.out.println("   orElse(null) → NullPointerException (JDK 25)"); }
        String r = ScopedValue.where(USER, "alice").where(TRACE, "t-1").call(() -> deep(50) + "/" + TRACE.get());
        System.out.println("   where(USER, alice).where(TRACE, t-1).call(50단계 깊은 호출에서 get) → " + r);
        System.out.println("   call이 끝난 뒤: isBound=" + USER.isBound());
        try {
            ScopedValue.where(USER, "bob").run(() -> { throw new IllegalStateException("요청 처리 실패"); });
        } catch (IllegalStateException e) {
            System.out.println("   범위 안에서 예외 → 그대로 밖으로: " + e.getMessage() + " · 그 뒤 isBound=" + USER.isBound());
        }
    }

    // ───────────── ② 다시 묶기 ─────────────
    static void rebinding() {
        System.out.println("② 바꾸기는 없고, 안쪽 범위에서 다시 묶기만");
        List<String> log = new ArrayList<>();
        ScopedValue.where(USER, "alice").run(() -> {
            log.add("바깥 " + USER.get());
            ScopedValue.where(USER, "admin(대행)").run(() -> log.add("안쪽 " + USER.get()));
            log.add("다시 바깥 " + USER.get());
        });
        System.out.println("   " + String.join(" → ", log) + " (안쪽이 끝나면 자동으로 원래 값)");
        boolean hasSet = Arrays.stream(ScopedValue.class.getMethods()).anyMatch(m -> m.getName().equals("set"));
        System.out.println("   ScopedValue에 set 메서드가 있나? " + hasSet);
    }

    // ───────────── ③ 물려주기 ─────────────
    static void inheritance() throws Exception {
        System.out.println("③ 어떤 스레드가 값을 보나 (USER=alice로 묶은 범위 안에서 만든 스레드들)");
        ScopedValue.where(USER, "alice").call(() -> {
            String[] seen = new String[3];
            Thread p = Thread.ofPlatform().start(() -> seen[0] = USER.orElse("안 보임"));
            Thread v = Thread.ofVirtual().start(() -> seen[1] = USER.orElse("안 보임"));
            p.join(); v.join();
            try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) { seen[2] = ex.submit(() -> USER.orElse("안 보임")).get(); }
            String sts;
            try (var scope = StructuredTaskScope.open(Joiner.<String>allSuccessfulOrThrow())) {
                scope.fork(() -> USER.orElse("안 보임"));
                sts = scope.join().findFirst().get().get();
            }
            System.out.println("   새 플랫폼 스레드: " + seen[0] + " · 새 가상 스레드: " + seen[1] + " · 실행기: " + seen[2] + " · StructuredTaskScope.fork: " + sts);
            return null;
        });
    }

    // ───────────── ④ 묶기 비용과 읽기 비용 ─────────────
    static long sink;
    static void bindingCost() throws Exception {
        System.out.println("④ 요청 1천만 번 흉내: 문맥 묶고 → 안에서 10번 읽고 → 풀기 (2번째 측정)");
        Runnable bodySv = () -> { for (int i = 0; i < 10; i++) sink += USER.get().length(); };
        Runnable bodyTl = () -> { for (int i = 0; i < 10; i++) sink += TL_USER.get().length(); };
        for (int rep = 0; rep < 2; rep++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < 10_000_000; i++) ScopedValue.where(USER, "alice").run(bodySv);
            long t1 = System.nanoTime();
            for (int i = 0; i < 10_000_000; i++) { TL_USER.set("alice"); try { bodyTl.run(); } finally { TL_USER.remove(); } }
            long t2 = System.nanoTime();
            if (rep == 1) System.out.printf("   ScopedValue.where(…).run(…)        요청 1번당 %.1f ns%n   ThreadLocal set → run → remove     요청 1번당 %.1f ns%n", (t1 - t0) / 1e7, (t2 - t1) / 1e7);
        }
    }

    // ───────────── ⑤ 값이 많아지면 ─────────────
    static void manyValues() throws Exception {
        System.out.println("⑤ 한 범위에 ScopedValue를 여럿 묶고 돌아가며 읽기 — 읽기 1번당 (캐시 기본 16칸)");
        for (int n : new int[] { 1, 8, 16, 32, 64 }) {
            @SuppressWarnings("unchecked") ScopedValue<Integer>[] keys = new ScopedValue[n];
            ScopedValue.Carrier c = null;
            for (int i = 0; i < n; i++) { keys[i] = ScopedValue.newInstance(); c = c == null ? ScopedValue.where(keys[i], i) : c.where(keys[i], i); }
            long[] best = { Long.MAX_VALUE };
            c.run(() -> {
                for (int rep = 0; rep < 3; rep++) {
                    long t0 = System.nanoTime(); long s = 0;
                    for (int i = 0; i < 20_000_000; i++) s += keys[i % n].get();
                    best[0] = Math.min(best[0], System.nanoTime() - t0); sink += s;
                }
            });
            System.out.printf("   값 %2d개: %.2f ns%n", n, best[0] / 2e7);
        }
    }

    // ───────────── ⑥ 물려줄 때의 메모리 ─────────────
    static final List<InheritableThreadLocal<byte[]>> ITLS = new ArrayList<>();
    static final List<ScopedValue<byte[]>> SVS = new ArrayList<>();
    static { for (int i = 0; i < 10; i++) { ITLS.add(new InheritableThreadLocal<>()); SVS.add(ScopedValue.newInstance()); } }
    static long heap() { for (int i = 0; i < 3; i++) System.gc(); return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }

    static void inheritMemory() throws Exception {
        System.out.println("⑥ 문맥 값 10개를 가진 부모가 자식 가상 스레드 2만 개를 띄우고, 자식들이 기다리는 동안의 힙");
        int N = 20_000;
        // InheritableThreadLocal: 자식마다 지도를 복사
        for (InheritableThreadLocal<byte[]> t : ITLS) t.set(new byte[64]);
        long h0 = heap();
        CountDownLatch ready = new CountDownLatch(N), release = new CountDownLatch(1);
        List<Thread> ts = new ArrayList<>(N);
        for (int i = 0; i < N; i++) ts.add(Thread.ofVirtual().start(() -> { ITLS.get(3).get(); ready.countDown(); try { release.await(); } catch (InterruptedException e) { } }));
        ready.await();
        long h1 = heap();
        release.countDown(); for (Thread t : ts) t.join();
        for (InheritableThreadLocal<byte[]> t : ITLS) t.remove();
        System.out.printf("   InheritableThreadLocal 10개   힙 %,6.1f MiB → 자식 하나당 %,5.0f 바이트%n", (h1 - h0) / 1048576.0, (h1 - h0) / (double) N);

        // ScopedValue: 자식은 부모의 묶음(Snapshot)을 가리키기만
        ScopedValue.Carrier c = null;
        for (ScopedValue<byte[]> s : SVS) c = c == null ? ScopedValue.where(s, new byte[64]) : c.where(s, new byte[64]);
        c.call(() -> {
            long g0 = heap();
            CountDownLatch rdy = new CountDownLatch(N), rel = new CountDownLatch(1);
            try (var scope = StructuredTaskScope.open(Joiner.awaitAll())) {
                for (int i = 0; i < N; i++) scope.fork(() -> { SVS.get(3).get(); rdy.countDown(); rel.await(); return null; });
                rdy.await();
                long g1 = heap();
                rel.countDown();
                scope.join();
                System.out.printf("   ScopedValue 10개 + fork         힙 %,6.1f MiB → 자식 하나당 %,5.0f 바이트%n", (g1 - g0) / 1048576.0, (g1 - g0) / (double) N);
            }
            return null;
        });
        System.out.println("   (가상 스레드 자체의 비용이 둘 다에 들어 있어요 — 차이가 상속 방식의 비용)");
    }

    // ───────────── ⑦ 안의 객체는 바꿀 수 있어요 ─────────────
    record RequestContext(String user, AtomicInteger dbCalls) { }
    static final ScopedValue<RequestContext> CTX = ScopedValue.newInstance();
    static void callDb() { CTX.get().dbCalls().incrementAndGet(); }
    static void mutableInside() throws Exception {
        System.out.println("⑦ 묶음은 못 바꾸지만, 묶은 객체의 내용은 바꿀 수 있어요");
        RequestContext ctx = new RequestContext("alice", new AtomicInteger());
        ScopedValue.where(CTX, ctx).call(() -> {
            try (var scope = StructuredTaskScope.open()) {
                for (int i = 0; i < 5; i++) scope.fork(() -> { callDb(); callDb(); return null; });
                scope.join();
            }
            return null;
        });
        System.out.println("   하위 작업 5개가 각 2번 DB 호출 → ctx.dbCalls = " + ctx.dbCalls().get() + " (스레드 안전한 객체여야 해요)");
    }
}
