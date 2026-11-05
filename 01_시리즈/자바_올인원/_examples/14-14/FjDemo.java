import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;

/**
 * 14-14 Fork/Join과 작업 훔치기.
 *   java FjDemo      → ①~⑦ 전부
 */
public class FjDemo {
    static long ms(long t0) { return (System.nanoTime() - t0) / 1_000_000; }

    public static void main(String[] a) throws Exception {
        if (a.length == 2 && a[0].equals("fib")) { System.out.println(fibChild(Integer.parseInt(a[1]))); return; }
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        thresholds();
        forkPatterns();
        stealing();
        commonPool();
        blocking();
        exceptions();
    }

    // ───────────── ① 합계 — 문턱값에 따라 ─────────────
    static final AtomicLong TASKS = new AtomicLong();
    static final class Sum extends RecursiveTask<Long> {
        final long[] arr; final int lo, hi, threshold;
        Sum(long[] arr, int lo, int hi, int threshold) { this.arr = arr; this.lo = lo; this.hi = hi; this.threshold = threshold; }
        @Override protected Long compute() {
            TASKS.incrementAndGet();
            if (hi - lo <= threshold) {
                long s = 0;
                for (int i = lo; i < hi; i++) s += arr[i] * arr[i] % 7;      // 약간의 계산
                return s;
            }
            int mid = (lo + hi) >>> 1;
            Sum left = new Sum(arr, lo, mid, threshold), right = new Sum(arr, mid, hi, threshold);
            left.fork();                     // 왼쪽은 내 덱에 넣어 두고 (남이 훔쳐 갈 수 있게)
            long r = right.compute();        // 오른쪽은 내가 바로
            return left.join() + r;          // 왼쪽 결과를 기다림 (그동안 다른 일을 거듦)
        }
    }
    static long seq(long[] arr) { long s = 0; for (long v : arr) s += v * v % 7; return s; }

    static void thresholds() throws Exception {
        System.out.println("① long 5천만 개의 (x² mod 7) 합 — 문턱값별 (3번 중 가장 빠른 값)");
        long[] arr = new long[50_000_000];
        for (int i = 0; i < arr.length; i++) arr[i] = i * 2654435761L;
        ForkJoinPool pool = new ForkJoinPool(2);
        long expect = seq(arr);
        for (int w = 0; w < 3; w++) { seq(arr); pool.invoke(new Sum(arr, 0, arr.length, 10_000)); }
        long best = Long.MAX_VALUE;
        for (int r = 0; r < 3; r++) { long t0 = System.nanoTime(); if (seq(arr) != expect) throw new AssertionError(); best = Math.min(best, System.nanoTime() - t0); }
        System.out.printf("   %-34s %,6.0f ms%n", "순차 for 문", best / 1e6);
        for (int th : new int[] { 100, 1_000, 10_000, 100_000, 1_000_000, 25_000_000 }) {
            best = Long.MAX_VALUE; long tasks = 0;
            for (int r = 0; r < 3; r++) {
                TASKS.set(0);
                long t0 = System.nanoTime();
                long got = pool.invoke(new Sum(arr, 0, arr.length, th));
                best = Math.min(best, System.nanoTime() - t0);
                if (got != expect) throw new AssertionError();
                tasks = TASKS.get();
            }
            System.out.printf("   ForkJoinPool(2), 문턱값 %,10d   %,6.0f ms · 작업 %,9d개%n", th, best / 1e6, tasks);
        }
        best = Long.MAX_VALUE;
        for (int r = 0; r < 3; r++) { long t0 = System.nanoTime(); long s = Arrays.stream(arr).parallel().map(v -> v * v % 7).sum(); if (s != expect) throw new AssertionError(); best = Math.min(best, System.nanoTime() - t0); }
        System.out.printf("   %-34s %,6.0f ms%n", "Arrays.stream(arr).parallel()", best / 1e6);
        pool.close();
    }

    // ───────────── ② fork 하는 모양 ─────────────
    static final class Fib extends RecursiveTask<Long> {
        final int n, mode;
        Fib(int n, int mode) { this.n = n; this.mode = mode; }
        @Override protected Long compute() {
            if (n < 20) return slow(n);
            Fib f1 = new Fib(n - 1, mode), f2 = new Fib(n - 2, mode);
            switch (mode) {
                case 0: f1.fork(); return f2.compute() + f1.join();           // 하나 fork, 하나는 직접
                case 1: f1.fork(); f2.fork(); return f1.join() + f2.join();    // 둘 다 fork, 순서 틀림
                case 2: f1.fork(); f2.fork(); return f2.join() + f1.join();    // 둘 다 fork, 나중 것부터 join
                case 3: invokeAll(f1, f2); return f1.join() + f2.join();       // invokeAll
                default: return f1.compute() + f2.compute();                   // fork 안 함 (한 스레드)
            }
        }
        static long slow(int n) { return n < 2 ? n : slow(n - 1) + slow(n - 2); }
    }
    static long fibChild(int m) {
        ForkJoinPool pool = new ForkJoinPool(2);
        for (int w = 0; w < 3; w++) pool.invoke(new Fib(32, m));
        long best = Long.MAX_VALUE;
        for (int r = 0; r < 5; r++) { long t0 = System.nanoTime(); pool.invoke(new Fib(36, m)); best = Math.min(best, System.nanoTime() - t0); }
        return best / 1_000_000;
    }
    static void forkPatterns() throws Exception {
        System.out.println("② fib(36)을 문턱 20까지 쪼개기 — fork/join 모양별 (모양마다 새 JVM 2개, 각 5번 중 가장 빠른 값)");
        String[] names = { "f1.fork(); f2.compute() + f1.join()", "f1.fork(); f2.fork(); f1.join() + f2.join()", "f1.fork(); f2.fork(); f2.join() + f1.join()", "invokeAll(f1, f2)", "fork 안 함: f1.compute() + f2.compute()" };
        String jbin = java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java").toString();
        for (int m = 0; m < 5; m++) {
            List<Long> v = new ArrayList<>();
            for (int j = 0; j < 2; j++) {
                Process p = new ProcessBuilder(jbin, "-cp", System.getProperty("java.class.path"), "FjDemo", "fib", String.valueOf(m)).redirectErrorStream(true).start();
                String out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).findFirst().orElse("-1");
                p.waitFor();
                v.add(Long.parseLong(out.trim()));
            }
            System.out.printf("   %-46s %s ms%n", names[m], v);
        }
        System.out.println("   (같은 JVM에서 모양들을 이어 재면 처음 잰 모양이 77 ms로 튀는 등 JIT 순서 영향이 컸어요)");
    }

    // ───────────── ③ 작업 훔치기 ─────────────
    static final class Uneven extends RecursiveAction {
        final int lo, hi; final ConcurrentHashMap<String, LongAdder> byThread;
        Uneven(int lo, int hi, ConcurrentHashMap<String, LongAdder> m) { this.lo = lo; this.hi = hi; this.byThread = m; }
        @Override protected void compute() {
            if (hi - lo <= 1) { work(lo); byThread.computeIfAbsent(Thread.currentThread().getName(), k -> new LongAdder()).add(cost(lo)); return; }
            int mid = (lo + hi) >>> 1;
            invokeAll(new Uneven(lo, mid, byThread), new Uneven(mid, hi, byThread));
        }
    }
    static int cost(int i) { return i < 32 ? 1 : 7; }                  // 뒤쪽 절반이 7배 무거움
    static void work(int i) { long t = System.nanoTime(), d = cost(i) * 2_000_000L; while (System.nanoTime() - t < d) Thread.onSpinWait(); }

    static void stealing() throws Exception {
        System.out.println("③ 앞 32개는 2 ms, 뒤 32개는 14 ms짜리 일 64개 — 일꾼 2명");
        // 고정 분할: 앞 절반 / 뒤 절반
        ExecutorService fixed = Executors.newFixedThreadPool(2);
        long t0 = System.nanoTime();
        Future<?> f1 = fixed.submit(() -> { for (int i = 0; i < 32; i++) work(i); });
        Future<?> f2 = fixed.submit(() -> { for (int i = 32; i < 64; i++) work(i); });
        f1.get(); f2.get();
        System.out.printf("   고정 분할(앞 절반·뒤 절반을 한 명씩)       %,4d ms (이론 합 64+448=512 ms, 둘이 나누면 256 ms)%n", ms(t0));
        fixed.close();
        ForkJoinPool pool = new ForkJoinPool(2);
        ConcurrentHashMap<String, LongAdder> by = new ConcurrentHashMap<>();
        t0 = System.nanoTime();
        pool.invoke(new Uneven(0, 64, by));
        long el = ms(t0);
        System.out.printf("   ForkJoinPool(2) + 반씩 쪼개기               %,4d ms · 훔친 횟수 %,d · 일꾼별 처리량(2 ms 단위) %s%n", el, pool.getStealCount(), new TreeMap<>(by));
        pool.close();
    }

    // ───────────── ④ 공용 풀 ─────────────
    static void commonPool() throws Exception {
        System.out.println("④ 공용 풀(commonPool)");
        System.out.println("   ForkJoinPool.commonPool().getParallelism() = " + ForkJoinPool.getCommonPoolParallelism() + " (코어 " + Runtime.getRuntime().availableProcessors() + " - 1)");
        Set<String> names = ConcurrentHashMap.newKeySet();
        IntStream.range(0, 2_000).parallel().forEach(i -> { names.add(Thread.currentThread().getName()); long t = System.nanoTime(); while (System.nanoTime() - t < 50_000) Thread.onSpinWait(); });
        System.out.println("   병렬 스트림이 쓴 스레드: " + new TreeSet<>(names) + " — 부른 스레드(main)도 함께 일함");
        ForkJoinPool custom = new ForkJoinPool(4);
        Set<String> names2 = ConcurrentHashMap.newKeySet();
        custom.submit(() -> IntStream.range(0, 2_000).parallel().forEach(i -> { names2.add(Thread.currentThread().getName().replaceAll("-\\d+-", "-N-")); long t = System.nanoTime(); while (System.nanoTime() - t < 50_000) Thread.onSpinWait(); })).get();
        System.out.println("   전용 ForkJoinPool(4) 안에서 실행한 병렬 스트림: 스레드 " + names2.size() + "개 " + new TreeSet<>(names2) + " — 그 풀을 씀");
        custom.close();
    }

    // ───────────── ⑤ 막히는 일 ─────────────
    static void blocking() throws Exception {
        System.out.println("⑤ ForkJoinPool(2)에 100 ms 막히는 일 8개");
        for (int kind = 0; kind < 2; kind++) {
            ForkJoinPool pool = new ForkJoinPool(2);
            AtomicInteger maxSize = new AtomicInteger();
            final int k = kind;
            long t0 = System.nanoTime();
            List<ForkJoinTask<?>> ts = new ArrayList<>();
            for (int i = 0; i < 8; i++) ts.add(pool.submit(() -> {
                try {
                    if (k == 0) Thread.sleep(100);
                    else ForkJoinPool.managedBlock(new ForkJoinPool.ManagedBlocker() {
                        boolean done;
                        public boolean block() throws InterruptedException { Thread.sleep(100); done = true; return true; }
                        public boolean isReleasable() { return done; }
                    });
                } catch (InterruptedException e) { }
                maxSize.accumulateAndGet(pool.getPoolSize(), Math::max);
            }));
            for (ForkJoinTask<?> t : ts) t.join();
            System.out.printf("   %-36s %,4d ms · 풀의 스레드 수 최대 %d%n", kind == 0 ? "Thread.sleep(100) 그대로" : "ForkJoinPool.managedBlock으로 감싸기", ms(t0), maxSize.get());
            pool.close();
        }
    }

    // ───────────── ⑥ 예외 ─────────────
    static void exceptions() {
        System.out.println("⑥ 하위 작업의 예외");
        ForkJoinPool pool = new ForkJoinPool(2);
        RecursiveTask<Integer> bad = new RecursiveTask<>() {
            @Override protected Integer compute() {
                RecursiveTask<Integer> child = new RecursiveTask<>() { @Override protected Integer compute() { throw new IllegalStateException("자식에서 터짐"); } };
                child.fork();
                return child.join() + 1;
            }
        };
        try { pool.invoke(bad); }
        catch (IllegalStateException e) { System.out.println("   invoke → " + e.getClass().getSimpleName() + ": " + e.getMessage() + " (같은 타입으로 다시 던져짐) · cause=" + (e.getCause() == null ? "null" : e.getCause().getClass().getSimpleName())); }
        System.out.println("   isCompletedAbnormally=" + bad.isCompletedAbnormally() + " · getException()=" + bad.getException().getClass().getSimpleName());
        pool.close();
    }
}
