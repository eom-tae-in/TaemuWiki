import java.nio.file.*;
import java.util.*;
import java.util.function.*;

/**
 * 17-09 마이크로벤치마크와 JMH — 순진한 벤치마크가 거짓말하는 이유를 하나씩 재고, JMH가 하는 일(포크·데우기·반복·블랙홀·통계)을
 * 직접 만든 작은 하니스로 흉내 내요. (이 환경에선 Maven 저장소에 닿지 않아 JMH 자체는 돌리지 않았어요.)
 *   javac -d out BenchLab.java && java -Dstdout.encoding=UTF-8 -cp out BenchLab
 */
public class BenchLab {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(BH));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static List<String> results(List<String> out) { return out.stream().filter(l -> l.startsWith("RESULT")).map(l -> l.substring(7)).toList(); }

    // ---------------- 작은 하니스(JMH 흉내) ----------------
    static volatile double vsink;
    /** 블랙홀: -XX:CompileCommand=blackhole,BenchLab::bh 이면 JIT이 "쓴 것으로" 처리하고 아무 일도 안 함(JDK 17+) */
    static void bh(double v) { }
    static volatile double d1 = 1, d2 = 2;                    // JMH의 옛 Blackhole 방식: volatile 두 개를 읽어 비교(절대 참이 안 됨)
    static double bait;
    static final String MODE = System.getProperty("bh", "compiler");   // static final → JIT이 상수로 보고 switch를 접음
    static void consume(double v) {
        switch (MODE) {
            case "compiler" -> bh(v);
            case "volatile" -> vsink = v;
            default -> { if (v == d1 & v == d2) bait = v; }
        }
    }
    /** 자식 JVM은 기본으로 컴파일러 블랙홀을 켜고 띄움 */
    static final String[] BH = { "-XX:+UnlockExperimentalVMOptions", "-XX:CompileCommand=quiet", "-XX:CompileCommand=blackhole,BenchLab::bh" };

    /** 한 반복 = 정해진 시간 동안 op를 되풀이하고 ns/op를 냄. JMH처럼 op마다 volatile 'done'을 읽어요 —
     *  이 읽기가 '획득(acquire)' 장벽이라 상태 필드 읽기와 그 계산이 측정 반복문 밖으로 빠지지 못해요. */
    static volatile boolean done;
    static double iteration(DoubleSupplier op, long nanos) {
        done = false;
        Thread timer = Thread.ofPlatform().daemon().start(() -> { try { Thread.sleep(nanos / 1_000_000); } catch (InterruptedException e) { } done = true; });
        long ops = 0, start = System.nanoTime();
        do { consume(op.getAsDouble()); ops++; } while (!done);
        long t = System.nanoTime() - start;
        try { timer.join(); } catch (InterruptedException e) { }
        return t / (double) ops;
    }
    static double[] measure(DoubleSupplier op, int warm, int meas, long iterNanos) {
        for (int i = 0; i < warm; i++) iteration(op, iterNanos);
        double[] r = new double[meas];
        for (int i = 0; i < meas; i++) r[i] = iteration(op, iterNanos);
        return r;
    }
    /** 평균과 99.9% 신뢰구간 반폭(t 분포, JMH가 기본으로 내는 것) */
    static String stat(double[] x) {
        int n = x.length;
        double m = Arrays.stream(x).average().orElse(0), v = 0;
        for (double d : x) v += (d - m) * (d - m);
        double sd = Math.sqrt(v / (n - 1)), t = tCrit(n - 1);
        return String.format("%.3f ± %.3f ns/op", m, t * sd / Math.sqrt(n));
    }
    static double tCrit(int df) {   // 양쪽 99.9%
        double[] tab = { 636.6, 31.60, 12.92, 8.610, 6.869, 5.959, 5.408, 5.041, 4.781, 4.587, 4.437, 4.318, 4.221, 4.140, 4.073, 4.015, 3.965, 3.922, 3.883, 3.850 };
        return df <= tab.length ? tab[df - 1] : df < 30 ? 3.7 : df < 60 ? 3.5 : 3.3;
    }

    public static void main(String[] a) throws Throwable {
        if (a.length > 0) { child(a); return; }
        deadCode();
        constantFolding();
        hoisting();
        warmup();
        orderEffect();
        timer();
        forks();
        blackholes();
    }

    static void child(String[] a) throws Throwable {
        switch (a[0]) {
            case "dce" -> dceChild(a[1]);
            case "fold" -> foldChild(a[1]);
            case "hoist" -> hoistChild();
            case "warm" -> warmChild();
            case "order" -> orderChild(a[1].split(","));
            case "timer" -> timerChild();
            case "fork" -> forkChild();
            case "bh" -> bhChild(a[1]);
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    // =============== ① 결과를 버리면 ===============
    static final int N = 1 << 16;
    static void sqrtDiscard(int n) { double s = 0; for (int i = 1; i <= n; i++) s += Math.sqrt(i); }              // 결과를 버림
    static void sqrtKeep(int n) { double s = 0; for (int i = 1; i <= n; i++) s += Math.sqrt(i); vsink = s; }      // 결과를 씀
    static void logDiscard(int n) { double s = 0; for (int i = 1; i <= n; i++) s += Math.log(i); }
    static void logKeep(int n) { double s = 0; for (int i = 1; i <= n; i++) s += Math.log(i); vsink = s; }
    static void dceChild(String which) {
        IntConsumer f = switch (which) { case "sqrtDrop" -> BenchLab::sqrtDiscard; case "sqrtKeep" -> BenchLab::sqrtKeep; case "logDrop" -> BenchLab::logDiscard; default -> BenchLab::logKeep; };
        for (int r = 0; r < 3000; r++) f.accept(1000);                 // 데우기
        long best = Long.MAX_VALUE;
        for (int r = 0; r < 20; r++) { long t = System.nanoTime(); for (int k = 0; k < 100; k++) f.accept(N); best = Math.min(best, System.nanoTime() - t); }
        System.out.printf("RESULT %s %.3f%n", switch (which) { case "sqrtDrop" -> "sqrt 버림"; case "sqrtKeep" -> "sqrt 씀"; case "logDrop" -> "log 버림"; default -> "log 씀"; }, best / 100.0 / N);
    }
    static void deadCode() throws Exception {
        System.out.println("① 결과를 버리면 — 순진한 반복문으로 Math.sqrt/log 합 구하기 (ns/원소, 데운 뒤 20번 중 최소, 경우마다 새 JVM)");
        List<String> r = new ArrayList<>();
        for (String w : new String[] { "sqrtDrop", "sqrtKeep", "logDrop", "logKeep" }) r.addAll(results(run("BenchLab", "dce", w)));
        System.out.println("   " + r);
    }

    // =============== ② 상수 접기 ===============
    static final double CONST = 42.0;
    double field = 42.0;
    static void foldChild(String which) {
        BenchLab s = new BenchLab();
        DoubleSupplier op = which.equals("const") ? () -> Math.sqrt(CONST) : () -> Math.sqrt(s.field);
        System.out.printf("RESULT %s %s%n", which.equals("const") ? "상수 입력" : "필드 입력", stat(measure(op, 5, 8, 100_000_000L)));
    }
    static void constantFolding() throws Exception {
        System.out.println("\n② 상수 접기 — Math.sqrt(42.0)을 하니스(컴파일러 블랙홀로 소비)로 재기");
        System.out.println("   " + results(run("BenchLab", "fold", "const")).get(0) + " | " + results(run("BenchLab", "fold", "field")).get(0));
    }

    // =============== ③ 반복문 밖으로 빠짐 ===============
    static double hoistNaive(double x, int n) { double s = 0; for (int i = 0; i < n; i++) s += Math.sqrt(x); return s; }   // sqrt(x)는 반복마다 같음
    static void hoistChild() {
        BenchLab s = new BenchLab();
        for (int r = 0; r < 3000; r++) vsink = hoistNaive(s.field, 1000);
        long best = Long.MAX_VALUE;
        for (int r = 0; r < 20; r++) { long t = System.nanoTime(); vsink = hoistNaive(s.field, 1_000_000); best = Math.min(best, System.nanoTime() - t); }
        System.out.printf("RESULT 순진한 반복문 %.3f ns/op | 하니스(호출마다 소비) %s%n", best / 1e6, stat(measure(() -> Math.sqrt(s.field), 5, 8, 100_000_000L)));
    }
    static void hoisting() throws Exception {
        System.out.println("\n③ 반복문 안에서 같은 계산 — s += Math.sqrt(x)를 100만 번 (x는 반복 내내 같음)");
        System.out.println("   " + results(run("BenchLab", "hoist")).get(0));
    }

    // =============== ④ 데우기 ===============
    static int[] data(int n) { int[] d = new int[n]; long x = 12345; for (int i = 0; i < n; i++) { x = x * 6364136223846793005L + 1442695040888963407L; d[i] = (int) (x >>> 33); } return d; }
    static void insertionSortish(int[] d) {   // 손으로 짠 정렬(셸 정렬) — 처음엔 인터프리터
        for (int gap = d.length / 2; gap > 0; gap /= 2)
            for (int i = gap; i < d.length; i++) { int t = d[i], j = i; while (j >= gap && d[j - gap] > t) { d[j] = d[j - gap]; j -= gap; } d[j] = t; }
    }
    static void warmChild() {
        int[] base = data(20_000);
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < 12; r++) {
            int[] d = base.clone();
            long t = System.nanoTime();
            insertionSortish(d);
            sb.append(String.format(" %.2f", (System.nanoTime() - t) / 1e6));
        }
        System.out.println("RESULT" + sb);
    }
    static void warmup() throws Exception {
        System.out.println("\n④ 데우기 — 정수 2만 개 셸 정렬을 같은 JVM에서 12번 (ms)");
        for (String[] f : new String[][] { {}, { "-Xint" } }) {
            List<String> args = new ArrayList<>(List.of(f));
            args.addAll(List.of("BenchLab", "warm"));
            System.out.println("   " + (f.length == 0 ? "기본  " : "-Xint ") + results(run(args.toArray(String[]::new))).get(0));
        }
    }

    // =============== ⑤ 순서 효과 ===============
    interface Shape { int area(); }
    record Sq(int s) implements Shape { public int area() { return s * s; } }
    record Rect(int w, int h) implements Shape { public int area() { return w * h; } }
    record Tri(int b, int h) implements Shape { public int area() { return b * h / 2; } }
    static Shape[] shapes(String kind) {
        Shape[] s = new Shape[1024];
        for (int i = 0; i < s.length; i++) s[i] = switch (kind) { case "Sq" -> new Sq(i); case "Rect" -> new Rect(i, 3); default -> new Tri(i, 4); };
        return s;
    }
    static long total(Shape[] s) { long t = 0; for (Shape x : s) t += x.area(); return t; }   // 세 벤치마크가 같이 쓰는 코드
    static void orderChild(String[] kinds) {
        for (String k : kinds) {
            Shape[] s = shapes(k);
            System.out.printf("RESULT %s %s%n", k, stat(measure(() -> total(s), 5, 8, 100_000_000L)).replace(" ns/op", ""));
        }
    }
    static void orderEffect() throws Exception {
        System.out.println("\n⑤ 순서 효과 — 모양 1,024개의 넓이 합(배열마다 한 타입). 같은 JVM에서 차례로 vs 벤치마크마다 새 JVM(포크) (ns/op = 배열 한 번)");
        System.out.println("   같은 JVM, Sq → Rect → Tri: " + results(run("BenchLab", "order", "Sq,Rect,Tri")));
        System.out.println("   같은 JVM, Tri → Rect → Sq: " + results(run("BenchLab", "order", "Tri,Rect,Sq")));
        List<String> forked = new ArrayList<>();
        for (String k : new String[] { "Sq", "Rect", "Tri" }) forked.addAll(results(run("BenchLab", "order", k)));
        System.out.println("   각자 새 JVM:              " + forked);
    }

    // =============== ⑥ 타이머 ===============
    static void timerChild() {
        long acc = 0;
        for (int i = 0; i < 2_000_000; i++) acc += System.nanoTime();
        long t = System.nanoTime();
        for (int i = 0; i < 10_000_000; i++) acc += System.nanoTime();
        double cost = (System.nanoTime() - t) / 1e7;
        long minDelta = Long.MAX_VALUE;
        for (int i = 0; i < 1_000_000; i++) { long x = System.nanoTime(), y = System.nanoTime(); if (y > x) minDelta = Math.min(minDelta, y - x); }
        long a = System.currentTimeMillis(), b;
        do { b = System.currentTimeMillis(); } while (b == a);
        System.out.printf("RESULT nanoTime 한 번 %.1f ns · 연속 두 번의 최소 차이 %d ns · currentTimeMillis 눈금 %d ms%s%n", cost, minDelta, b - a, acc == 42 ? "!" : "");
    }
    static void timer() throws Exception {
        System.out.println("\n⑥ 타이머 — System.nanoTime의 비용과 해상도");
        System.out.println("   " + results(run("BenchLab", "timer")).get(0));
    }

    // =============== ⑦ 포크 간 변동 ===============
    static void forkChild() {
        HashMap<String, Integer> m = new HashMap<>();
        String[] keys = new String[1000];
        for (int i = 0; i < keys.length; i++) { keys[i] = "key-" + (i * 7919 % 100_000); m.put(keys[i], i); }
        int[] idx = { 0 };
        double[] r = measure(() -> m.get(keys[(idx[0]++ & 0x7fffffff) % 1000]), 5, 5, 100_000_000L);
        System.out.printf("RESULT %s%n", stat(r));
    }
    static void forks() throws Exception {
        System.out.println("\n⑦ 같은 벤치마크(HashMap<String,Integer>.get)를 새 JVM 8개에서 — 포크마다 평균 ± 99.9% 구간");
        List<Double> means = new ArrayList<>();
        for (int f = 0; f < 8; f++) {
            String r = results(run("BenchLab", "fork")).get(0);
            means.add(Double.parseDouble(r.split(" ")[0]));
            System.out.println("   포크 " + (f + 1) + ": " + r);
        }
        double[] m = means.stream().mapToDouble(Double::doubleValue).toArray();
        System.out.printf("   포크 평균들의 범위 %.3f ~ %.3f · 전체 %s%n", Arrays.stream(m).min().getAsDouble(), Arrays.stream(m).max().getAsDouble(), stat(m));
    }

    // =============== ⑧ 블랙홀의 값 ===============
    static void bhChild(String which) {
        BenchLab s = new BenchLab();
        DoubleSupplier op = switch (which) { case "empty" -> () -> s.field; case "sqrt" -> () -> Math.sqrt(s.field); default -> () -> Math.log(s.field); };
        System.out.printf("RESULT %s%n", stat(measure(op, 5, 8, 100_000_000L)).replace(" ns/op", ""));
    }
    static String bhRow(String mode) throws Exception {
        List<String> r = new ArrayList<>();
        for (String w : new String[] { "empty", "sqrt", "log" }) r.add((w.equals("empty") ? "빈 연산 " : w + " ") + results(run("-Dbh=" + mode, "BenchLab", "bh", w)).get(0));
        return String.join(" · ", r) + " ns/op";
    }
    static void blackholes() throws Exception {
        System.out.println("\n⑧ 결과를 '소비'하는 방법의 비용 — 같은 하니스, 소비 방법만 바꿈 (연산마다 새 JVM)");
        System.out.println("   volatile 필드에 쓰기:               " + bhRow("volatile"));
        System.out.println("   volatile 두 개 읽어 비교(옛 JMH):   " + bhRow("jmh"));
        System.out.println("   컴파일러 블랙홀(CompileCommand):    " + bhRow("compiler"));
    }
}
