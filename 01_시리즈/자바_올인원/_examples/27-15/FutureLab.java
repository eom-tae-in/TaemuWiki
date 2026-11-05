import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/**
 * 27-15 진행 중인 프로젝트 — JDK 25에서 각 프로젝트가 풀려는 문제를 재 봐요.
 * ① Valhalla: 정체성이 있는 객체의 비용(박싱·포인터 배열 vs 평평한 배열), ② Leyden: 시작할 때 JIT가 하는 일의 양,
 * ③ Loom: 구조적 동시성(25 미리보기), ④ Panama: Vector API(인큐베이터), ⑤ Amber: 기본형 패턴(25 미리보기).
 * 파일은 work/에만 두고 지워요.
 */
public class FutureLab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            valhalla();
            leyden();
            loom();
            panama();
            amber();
        } finally {
            clean();
        }
    }

    record Out(String text, int rc, long ms) { }

    static Out run(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        long t = System.nanoTime();
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int rc = p.waitFor();
        return new Out(out.strip(), rc, (System.nanoTime() - t) / 1_000_000);
    }

    static Out run(String... cmd) throws Exception { return run(List.of(cmd)); }

    static String compile(Path out, String... args) {
        List<String> a = new ArrayList<>(List.of("-Xlint:-options", "-nowarn", "-d", out.toString()));
        a.addAll(List.of(args));
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), a.toArray(String[]::new));
        return rc == 0 ? "" : err.toString().lines().filter(l -> l.contains("error")).findFirst().orElse("오류");
    }

    static List<String> body(Out o) {
        return o.text().lines().filter(l -> !l.startsWith("WARNING") && !l.isBlank() && !l.startsWith("Note:")).toList();
    }

    // ---------- ① Valhalla ----------

    static void valhalla() throws Exception {
        System.out.println("① Valhalla가 없애려는 비용 — 정체성(identity) 있는 객체: 머리(헤더) + 참조 + 흩어진 메모리");
        Path d = W.resolve("v");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Layout.java"), """
                public class Layout {
                    record Point(int x, int y) { }
                    static long used() { System.gc(); Runtime r = Runtime.getRuntime(); return r.totalMemory() - r.freeMemory(); }
                    public static void main(String[] a) {
                        int n = 2_000_000;
                        long b = used();
                        int[] flat = new int[2 * n];
                        for (int i = 0; i < n; i++) { flat[2 * i] = i; flat[2 * i + 1] = i; }
                        long flatBytes = used() - b;
                        b = used();
                        Point[] objs = new Point[n];
                        for (int i = 0; i < n; i++) objs[i] = new Point(i, i);
                        long objBytes = used() - b;
                        b = used();
                        java.util.List<Integer> boxed = new java.util.ArrayList<>(n);
                        for (int i = 0; i < n; i++) boxed.add(i + 1000);
                        long boxedBytes = used() - b;
                        java.util.Collections.shuffle(java.util.Arrays.asList(objs));
                        long best1 = Long.MAX_VALUE, best2 = Long.MAX_VALUE, s = 0;
                        for (int r = 0; r < 8; r++) {
                            long t = System.nanoTime(); for (int i = 0; i < flat.length; i++) s += flat[i]; best1 = Math.min(best1, System.nanoTime() - t);
                            t = System.nanoTime(); for (Point p : objs) s += p.x() + p.y(); best2 = Math.min(best2, System.nanoTime() - t);
                        }
                        System.out.printf("점 %d개: int[] 평평하게 %.1fMB | Point[] 객체 %.1fMB(%.1f배) | 박싱 Integer 리스트 %.1fMB%n",
                                n, flatBytes / 1048576.0, objBytes / 1048576.0, objBytes / (double) flatBytes, boxedBytes / 1048576.0);
                        System.out.printf("합 구하기(가장 빠른 회): int[] %.2fms | 섞인 Point[] %.2fms(%.1f배) (%d)%n", best1 / 1e6, best2 / 1e6, best2 / (double) best1, s % 10);
                        Integer c = 128, e = 128;
                        System.out.println("Integer 128 == 128 → " + (c == e) + " (값이 같아도 다른 객체), equals → " + c.equals(e) + " | 리스트 끝 " + boxed.get(n - 1));
                    }
                }
                """);
        compile(d, d.resolve("Layout.java").toString());
        for (String opt : List.of("", "-XX:+UseCompactObjectHeaders")) {
            List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8", "-Xmx1g"));
            if (!opt.isEmpty()) cmd.add(opt);
            cmd.addAll(List.of("-cp", d.toString(), "Layout"));
            System.out.println("  " + (opt.isEmpty() ? "기본" : opt) + ":");
            body(run(cmd)).forEach(l -> System.out.println("    " + l));
        }
        System.out.println();
    }

    // ---------- ② Leyden ----------

    static void leyden() throws Exception {
        System.out.println("② Leyden이 줄이려는 일 — 시작할 때 JIT가 컴파일하는 양(AOT 코드 컴파일은 JDK 28의 JEP 544)");
        Path d = W.resolve("l");
        Files.createDirectories(d.resolve("src"));
        Files.writeString(d.resolve("src/App.java"), """
                import java.util.*;
                import java.util.stream.*;
                import java.lang.management.*;
                public class App {
                    public static void main(String[] a) {
                        long t0 = System.nanoTime();
                        var list = IntStream.range(0, 50000).mapToObj(i -> "item" + i).collect(Collectors.toList());
                        var m = list.stream().collect(Collectors.groupingBy(s -> s.length(), TreeMap::new, Collectors.counting()));
                        long work = (System.nanoTime() - t0) / 1_000_000;
                        CompilationMXBean c = ManagementFactory.getCompilationMXBean();
                        System.out.print("일 " + work + "ms, 그동안 JIT 컴파일 시간 누적 " + c.getTotalCompilationTime() + "ms, 결과 " + m);
                    }
                }
                """);
        compile(d.resolve("cls"), d.resolve("src/App.java").toString());
        Path jar = d.resolve("app.jar");
        ToolProvider.findFirst("jar").orElseThrow().run(System.out, System.err, "cf", jar.toString(), "-C", d.resolve("cls").toString(), ".");
        Out pc = run(JAVA, "-Dstdout.encoding=UTF-8", "-XX:+PrintCompilation", "-cp", jar.toString(), "App");
        long compiled = pc.text().lines().filter(l -> l.matches("\\s*\\d+\\s+\\d+.*")).count();
        long c2 = pc.text().lines().filter(l -> l.matches("\\s*\\d+\\s+\\d+\\s+[%sbn! ]*4\\s+.*")).count();
        System.out.println("  -XX:+PrintCompilation: 이 짧은 앱 하나가 끝날 때까지 JIT 컴파일 " + compiled + "건(그중 C2 " + c2 + "건)");
        Path aot = d.resolve("app.aot");
        run(JAVA, "-XX:AOTCacheOutput=" + aot, "-cp", jar.toString(), "App");
        for (int i = 0; i < 3; i++) {
            Out p = run(JAVA, "-Dstdout.encoding=UTF-8", "-cp", jar.toString(), "App");
            Out q = run(JAVA, "-Dstdout.encoding=UTF-8", "-XX:AOTCache=" + aot, "-cp", jar.toString(), "App");
            System.out.println("  " + (i + 1) + "회 기본 전체 " + p.ms() + "ms(" + p.text().replaceAll(", 결과.*", "") + ") | 25의 AOT 캐시 " + q.ms() + "ms(" + q.text().replaceAll(", 결과.*", "") + ")");
        }
        Files.deleteIfExists(aot);
        System.out.println("  (25의 AOT 캐시엔 클래스·링크·프로파일까지만 있어요. 28의 JEP 544는 컴파일된 기계어까지 담아 이 JIT 시간을 줄이려 해요)");
        System.out.println();
    }

    // ---------- ③ Loom ----------

    static void loom() throws Exception {
        System.out.println("③ Loom의 남은 조각 — 구조적 동시성(25 미리보기, JEP 505 → 28 정식 JEP 543)");
        Path d = W.resolve("sc");
        Files.createDirectories(d);
        Files.writeString(d.resolve("SC.java"), """
                import java.util.concurrent.StructuredTaskScope;
                public class SC {
                    public static void main(String[] a) {
                        long t = System.nanoTime();
                        String r;
                        try (var scope = StructuredTaskScope.open()) {
                            scope.fork(() -> { try { Thread.sleep(2000); return "재고"; } catch (InterruptedException e) { System.out.println("느린 '재고 조회'는 취소됨(인터럽트)"); throw e; } });
                            scope.fork(() -> { Thread.sleep(100); throw new IllegalStateException("결제 실패"); });
                            scope.join();
                            r = "모두 성공";
                        } catch (Exception e) {
                            r = e.getClass().getSimpleName() + " ← 원인 " + e.getCause();
                        }
                        System.out.println(r + " | 걸린 시간 " + (System.nanoTime() - t) / 1_000_000 + "ms (2초를 기다리지 않음)");
                    }
                }
                """);
        String c = compile(d, "--release", "25", "--enable-preview", d.resolve("SC.java").toString());
        if (!c.isEmpty()) { System.out.println("  컴파일 실패 " + c); return; }
        body(run(JAVA, "-Dstdout.encoding=UTF-8", "--enable-preview", "-cp", d.toString(), "SC")).forEach(l -> System.out.println("  " + l));
        System.out.println();
    }

    // ---------- ④ Panama ----------

    static void panama() throws Exception {
        System.out.println("④ Panama의 남은 조각 — Vector API(16부터 인큐베이터, 25에서 10차, Valhalla를 기다리는 중)");
        Path d = W.resolve("vec");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Vec.java"), """
                import jdk.incubator.vector.*;
                public class Vec {
                    static final VectorSpecies<Float> S = FloatVector.SPECIES_PREFERRED;
                    static float scalar(float[] a, float[] b) { float s = 0; for (int i = 0; i < a.length; i++) s += a[i] * b[i]; return s; }
                    static float vector(float[] a, float[] b) {
                        var acc = FloatVector.zero(S);
                        int i = 0;
                        for (; i < S.loopBound(a.length); i += S.length()) acc = FloatVector.fromArray(S, a, i).fma(FloatVector.fromArray(S, b, i), acc);
                        float s = acc.reduceLanes(VectorOperators.ADD);
                        for (; i < a.length; i++) s += a[i] * b[i];
                        return s;
                    }
                    public static void main(String[] x) {
                        int n = 1 << 20;
                        float[] a = new float[n], b = new float[n];
                        for (int i = 0; i < n; i++) { a[i] = (i % 7) * 0.5f; b[i] = (i % 5) * 0.25f; }
                        long bs = Long.MAX_VALUE, bv = Long.MAX_VALUE;
                        float r1 = 0, r2 = 0;
                        for (int r = 0; r < 30; r++) {
                            long t = System.nanoTime(); r1 = scalar(a, b); bs = Math.min(bs, System.nanoTime() - t);
                            t = System.nanoTime(); r2 = vector(a, b); bv = Math.min(bv, System.nanoTime() - t);
                        }
                        System.out.printf("벡터 폭 %d비트(float %d개씩) | 내적 100만 개: 일반 반복문 %.3fms, Vector API %.3fms(%.1f배) | 결과 차이 %.4f%%%n",
                                S.vectorBitSize(), S.length(), bs / 1e6, bv / 1e6, bs / (double) bv, Math.abs(r1 - r2) / Math.abs(r1) * 100);
                    }
                }
                """);
        String c = compile(d, "--add-modules", "jdk.incubator.vector", d.resolve("Vec.java").toString());
        if (!c.isEmpty()) { System.out.println("  컴파일 실패 " + c); return; }
        Out o = run(JAVA, "-Dstdout.encoding=UTF-8", "--add-modules", "jdk.incubator.vector", "-cp", d.toString(), "Vec");
        System.out.println("  " + o.text().lines().filter(l -> l.startsWith("WARNING")).findFirst().orElse("(경고 없음)"));
        body(o).forEach(l -> System.out.println("  " + l));
        System.out.println();
    }

    // ---------- ⑤ Amber ----------

    static void amber() throws Exception {
        System.out.println("⑤ Amber의 다음 조각 — 기본형 패턴(23~27 미리보기): 값이 '손실 없이' 들어가는지로 판단");
        Path d = W.resolve("pp");
        Files.createDirectories(d);
        Files.writeString(d.resolve("PP.java"), """
                public class PP {
                    static String f(int i) { return switch (i) { case byte b -> "byte " + b; case short s -> "short " + s; case int x -> "int " + x; }; }
                    public static void main(String[] a) {
                        int big = 300;
                        double d = 3.0, e = 3.5;
                        System.out.println("f(100)=" + f(100) + " | f(300)=" + f(300) + " | f(70000)=" + f(70000));
                        System.out.println("300 instanceof byte → " + (big instanceof byte) + " | 3.0 instanceof int → " + (d instanceof int n ? "참, n=" + n : "거짓")
                                + " | 3.5 instanceof int → " + (e instanceof int ? "참" : "거짓"));
                    }
                }
                """);
        String c = compile(d, "--release", "25", "--enable-preview", d.resolve("PP.java").toString());
        if (!c.isEmpty()) { System.out.println("  컴파일 실패 " + c); return; }
        body(run(JAVA, "-Dstdout.encoding=UTF-8", "--enable-preview", "-cp", d.toString(), "PP")).forEach(l -> System.out.println("  " + l));
        String nop = compile(d.resolve("x"), "--release", "25", d.resolve("PP.java").toString());
        System.out.println("  미리보기를 안 켜면 → " + nop.replace(d.resolve("PP.java").toString(), "PP.java"));
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
