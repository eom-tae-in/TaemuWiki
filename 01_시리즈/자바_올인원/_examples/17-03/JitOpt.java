import java.lang.classfile.*;
import java.lang.constant.*;
import java.lang.invoke.*;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;

/**
 * 17-03 JIT 최적화 기법 — 인라이닝(크기 문턱 325바이트, 깊이), 탈출 분석과 스칼라 치환(실패하는 세 경우),
 * 락 제거, 반복문 최적화(벡터화·펼치기·범위 검사 제거·long 반복), 인트린식, 죽은 코드 제거를 옵션을 꺼 가며 재요.
 *   javac -d out JitOpt.java && java -Dstdout.encoding=UTF-8 -cp out JitOpt
 */
public class JitOpt {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static String result(String... args) throws Exception {
        List<String> out = run(args);
        return out.stream().filter(l -> l.startsWith("RESULT")).findFirst().map(l -> l.substring(7)).orElse(String.join(" / ", out));
    }
    static final String DIAG = "-XX:+UnlockDiagnosticVMOptions";
    static volatile long sink;
    static volatile Object osink;
    static final com.sun.management.ThreadMXBean TM = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

    /** 데운 뒤 n번 실행해 ns/번과 바이트/번 */
    interface Body { long run(int i); }
    static String measure(Body b, int n) {
        long acc = 0;
        for (int r = 0; r < 5; r++) for (int i = 0; i < n; i++) acc += b.run(i);   // 데우기
        long best = Long.MAX_VALUE, bytes = 0;
        for (int r = 0; r < 5; r++) {
            long a0 = TM.getCurrentThreadAllocatedBytes(), s = System.nanoTime();
            for (int i = 0; i < n; i++) acc += b.run(i);
            long t = System.nanoTime() - s;
            if (t < best) { best = t; bytes = TM.getCurrentThreadAllocatedBytes() - a0; }
        }
        sink = acc;
        return String.format("%.2f ns/번 · %.1f 바이트/번", best / (double) n, bytes / (double) n);
    }

    public static void main(String[] a) throws Throwable {
        if (a.length > 0) { child(a); return; }
        inlining();
        escape();
        locks();
        loops();
        intrinsics();
        deadCode();
    }

    static void child(String[] a) throws Throwable {
        switch (a[0]) {
            case "inline" -> inlineChild(Integer.parseInt(a[1]));
            case "deep" -> System.out.println("RESULT " + measure(i -> d1(i), 20_000_000));
            case "ea" -> eaChild(a[1]);
            case "lock" -> lockChild(a[1]);
            case "loop" -> loopChild(a[1]);
            case "intrinsic" -> intrinsicChild(a[1]);
            case "dead" -> deadChild();
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    // =============== ① 인라이닝 ===============
    /** 바이트코드 크기가 정확히 정해진 f(int)와, 그것을 뜨겁게 부르는 run(int)을 가진 클래스를 만듦 */
    static MethodHandle makeInlineTest(int blocks) throws Exception {
        ClassDesc me = ClassDesc.of("InlineTarget");
        MethodTypeDesc ii = MethodTypeDesc.of(ConstantDescs.CD_int, ConstantDescs.CD_int);
        byte[] bytes = ClassFile.of().build(me, cb -> cb.withFlags(ClassFile.ACC_PUBLIC).withSuperclass(ConstantDescs.CD_Object)
                .withMethodBody("f", ii, ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, code -> {
                    // if (x == Integer.MIN_VALUE) { x = x*31 + k; …(blocks번, 실행되지 않는 큰 덩어리) }  return x + 1;
                    java.lang.classfile.Label skip = code.newLabel();
                    code.iload(0).ldc(code.constantPool().intEntry(Integer.MIN_VALUE)).if_icmpne(skip);
                    for (int k = 0; k < blocks; k++) code.iload(0).bipush(31).imul().bipush(k % 100).iadd().istore(0);   // 8바이트씩
                    code.labelBinding(skip).iload(0).iconst_1().iadd().ireturn();
                })
                .withMethodBody("run", MethodTypeDesc.of(ConstantDescs.CD_long, ConstantDescs.CD_int), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, code -> {
                    java.lang.classfile.Label loop = code.newLabel(), end = code.newLabel();
                    code.lconst_0().lstore(1).iconst_0().istore(3).labelBinding(loop).iload(3).iload(0).if_icmpge(end)
                            .lload(1).iload(3).invokestatic(me, "f", ii).i2l().ladd().lstore(1).iinc(3, 1).goto_(loop).labelBinding(end).lload(1).lreturn();
                }));
        Files.write(Path.of("InlineTarget.class"), bytes);   // 일반 클래스로 로드(이름이 PrintInlining에 그대로 보이게)
        Class<?> c = new java.net.URLClassLoader(new java.net.URL[] { Path.of(".").toUri().toURL() }, null).loadClass("InlineTarget");
        return MethodHandles.publicLookup().findStatic(c, "run", MethodType.methodType(long.class, int.class));
    }
    static void inlineChild(int blocks) throws Throwable {
        MethodHandle run = makeInlineTest(blocks);
        long acc = 0;
        for (int r = 0; r < 30; r++) acc += (long) run.invokeExact(100_000);
        long best = Long.MAX_VALUE;
        for (int r = 0; r < 20; r++) { long s = System.nanoTime(); acc += (long) run.invokeExact(1_000_000); best = Math.min(best, System.nanoTime() - s); }
        sink = acc;
        System.out.printf("RESULT %.2f%n", best / 1e6);
    }
    static void inlining() throws Exception {
        System.out.println("① 인라이닝 — f(x)는 늘 x + 1만 돌려주지만, 실행되지 않는 큰 if 블록으로 바이트코드 크기만 바꿈 (f를 100만 번 부르는 반복문 하나, ms)");
        for (int[] cfg : new int[][] { { 39 }, { 40 } }) {
            int blocks = cfg[0];
            int size = blocks * 8 + 10;
            List<String> out = run(DIAG, "-XX:+PrintInlining", "JitOpt", "inline", String.valueOf(blocks));
            String why = out.stream().filter(l -> l.contains("InlineTarget::f")).map(String::trim).reduce((x, y) -> y).orElse("?");
            Files.deleteIfExists(Path.of("InlineTarget.class"));
            String r = result("JitOpt", "inline", String.valueOf(blocks));                 // 시간은 PrintInlining 없이 따로
            System.out.printf("   f = %3d바이트 → %6s ms · PrintInlining: %s%n", size, r, why.replaceAll("\\s+", " ").replaceAll("^@ \\d+ ", ""));
            Files.deleteIfExists(Path.of("InlineTarget.class"));
        }
        System.out.printf("   깊이 20의 호출 사슬 d1→…→d20 (MaxInlineLevel=15): %s%n",
                run(DIAG, "-XX:+PrintInlining", "JitOpt", "deep").stream().filter(l -> l.contains("too deep")).map(l -> l.trim().replaceAll("\\s+", " ").replaceAll("^@ \\d+ ", "")).distinct().limit(2).toList());
        System.out.printf("   그 사슬 한 번 부르기: 기본 %s · MaxInlineLevel=25 %s%n", result("JitOpt", "deep"), result("-XX:MaxInlineLevel=25", "JitOpt", "deep"));
    }
    static int d1(int x) { return d2(x + 1); } static int d2(int x) { return d3(x + 1); } static int d3(int x) { return d4(x + 1); } static int d4(int x) { return d5(x + 1); }
    static int d5(int x) { return d6(x + 1); } static int d6(int x) { return d7(x + 1); } static int d7(int x) { return d8(x + 1); } static int d8(int x) { return d9(x + 1); }
    static int d9(int x) { return d10(x + 1); } static int d10(int x) { return d11(x + 1); } static int d11(int x) { return d12(x + 1); } static int d12(int x) { return d13(x + 1); }
    static int d13(int x) { return d14(x + 1); } static int d14(int x) { return d15(x + 1); } static int d15(int x) { return d16(x + 1); } static int d16(int x) { return d17(x + 1); }
    static int d17(int x) { return d18(x + 1); } static int d18(int x) { return d19(x + 1); } static int d19(int x) { return d20(x + 1); } static int d20(int x) { return x * 3; }

    // =============== ② 탈출 분석 ===============
    record Point(int x, int y) { int len2() { return x * x + y * y; } }
    static Point escaped;
    static void keep(Point p) { if (p.x == Integer.MIN_VALUE) escaped = p; }   // 거의 아무것도 안 하지만 인라인 안 되게 할 것
    static void eaChild(String kind) {
        Body b = switch (kind) {
            case "local" -> i -> new Point(i, i + 1).len2();
            case "escapeSometimes" -> i -> { Point p = new Point(i, i + 1); if ((i & 1023) == 0) escaped = p; return p.len2(); };
            case "notInlined" -> i -> { Point p = new Point(i, i + 1); keep(p); return p.len2(); };
            case "merge" -> i -> { Point p = (i & 1) == 0 ? new Point(i, 1) : new Point(1, i); return p.x() + p.y(); };
            default -> throw new IllegalArgumentException(kind);
        };
        System.out.println("RESULT " + measure(b, 10_000_000));
    }
    static void escape() throws Exception {
        System.out.println("② 탈출 분석 — 반복마다 new Point(i, i+1)을 만들고 필드만 읽기");
        System.out.println("   객체가 메서드 밖으로 안 나감         기본 " + result("JitOpt", "ea", "local") + "  |  -XX:-DoEscapeAnalysis " + result("-XX:-DoEscapeAnalysis", "JitOpt", "ea", "local"));
        System.out.println("   1,024번에 한 번 static 필드에 저장   기본 " + result("JitOpt", "ea", "escapeSometimes"));
        System.out.println("   인라인 안 되는 메서드에 넘김         기본 " + result("-XX:CompileCommand=quiet", "-XX:CompileCommand=dontinline,JitOpt::keep", "JitOpt", "ea", "notInlined")
                + "  |  인라인되면 " + result("JitOpt", "ea", "notInlined"));
        System.out.println("   조건에 따라 두 객체 중 하나          기본 " + result("JitOpt", "ea", "merge") + "  |  -XX:-ReduceAllocationMerges "
                + result(DIAG, "-XX:-ReduceAllocationMerges", "JitOpt", "ea", "merge"));
    }

    // =============== ③ 락 제거 ===============
    static void lockChild(String kind) {
        Body b = switch (kind) {
            case "buffer" -> i -> { StringBuffer sb = new StringBuffer(); sb.append(i).append(',').append(i + 1); return sb.length(); };
            case "builder" -> i -> { StringBuilder sb = new StringBuilder(); sb.append(i).append(',').append(i + 1); return sb.length(); };
            case "sync" -> i -> { Object lock = new Object(); long s; synchronized (lock) { s = i * 3L; } synchronized (lock) { s += i; } return s; };
            default -> throw new IllegalArgumentException(kind);
        };
        System.out.println("RESULT " + measure(b, 5_000_000));
    }
    static void locks() throws Exception {
        System.out.println("③ 락 제거 — 지역 객체의 synchronized");
        System.out.println("   지역 StringBuffer(동기화됨)       기본 " + result("JitOpt", "lock", "buffer") + "  |  -XX:-EliminateLocks " + result("-XX:-EliminateLocks", "JitOpt", "lock", "buffer"));
        System.out.println("   지역 StringBuilder(동기화 없음)   기본 " + result("JitOpt", "lock", "builder"));
        System.out.println("   synchronized(new Object()) 두 번   기본 " + result("JitOpt", "lock", "sync") + "  |  -XX:-EliminateLocks " + result("-XX:-EliminateLocks", "JitOpt", "lock", "sync"));
    }

    // =============== ④ 반복문 ===============
    static final int N = 1 << 20;
    static int[] A = new int[N], B = new int[N], IDX = new int[N];
    static long dot() { long s = 0; for (int i = 0; i < A.length; i++) s += A[i] * B[i]; return s; }
    static void addInto() { for (int i = 0; i < A.length; i++) A[i] = A[i] + B[i] * 3; }
    static long gather() { long s = 0; for (int i = 0; i < IDX.length; i++) s += A[IDX[i]]; return s; }
    static long direct() { long s = 0; for (int i = 0; i < IDX.length; i++) s += A[i]; return s; }
    static long intLoop() { long s = 0; for (int i = 0; i < N; i++) s += A[i]; return s; }
    static long longLoop() { long s = 0; for (long i = 0; i < N; i++) s += A[(int) i]; return s; }
    static void loopChild(String kind) {
        for (int i = 0; i < N; i++) { A[i] = i & 1023; B[i] = (i * 7) & 1023; IDX[i] = i; }
        Body b = switch (kind) {
            case "dot" -> i -> dot();
            case "add" -> i -> { addInto(); return A[i & 1023]; };
            case "gather" -> i -> gather();
            case "direct" -> i -> direct();
            case "int" -> i -> intLoop();
            case "long" -> i -> longLoop();
            default -> throw new IllegalArgumentException(kind);
        };
        long acc = 0;
        for (int r = 0; r < 200; r++) acc += b.run(r);
        long best = Long.MAX_VALUE;
        for (int r = 0; r < 100; r++) { long s = System.nanoTime(); acc += b.run(r); best = Math.min(best, System.nanoTime() - s); }
        sink = acc;
        System.out.printf("RESULT %.0f µs (원소당 %.2f ns)%n", best / 1e3, best / (double) N);
    }
    static void loops() throws Exception {
        System.out.println("④ 반복문 최적화 — int 배열 100만 칸(2^20), 한 번 도는 시간");
        System.out.println("   A[i] = A[i] + B[i]*3        기본 " + result("JitOpt", "loop", "add") + "  |  -XX:-UseSuperWord(벡터화 끔) " + result("-XX:-UseSuperWord", "JitOpt", "loop", "add"));
        System.out.println("   Σ A[i]*B[i] (long 합)       기본 " + result("JitOpt", "loop", "dot") + "  |  -XX:-UseSuperWord " + result("-XX:-UseSuperWord", "JitOpt", "loop", "dot"));
        System.out.println("   Σ A[i]                      기본 " + result("JitOpt", "loop", "direct") + "  |  펼치기 끔(LoopUnrollLimit=0) " + result("-XX:LoopUnrollLimit=0", "JitOpt", "loop", "direct")
                + "  |  범위 검사 끌어올리기 끔(-UseLoopPredicate) " + result("-XX:-UseLoopPredicate", "JitOpt", "loop", "direct"));
        System.out.println("   Σ A[IDX[i]] (간접 접근)       기본 " + result("JitOpt", "loop", "gather"));
        System.out.println("   반복 변수 int vs long         int " + result("JitOpt", "loop", "int") + "  |  long " + result("JitOpt", "loop", "long"));
    }

    // =============== ⑤ 인트린식 ===============
    static long[] L = new long[N];
    static void intrinsicChild(String kind) {
        for (int i = 0; i < N; i++) L[i] = i * 0x9E3779B97F4A7C15L;
        byte[] x = new byte[N], y = new byte[N];
        Body b = switch (kind) {
            case "bitCount" -> i -> { long s = 0; for (long v : L) s += Long.bitCount(v); return s; };
            case "arraysEquals" -> i -> Arrays.equals(x, y) ? 1 : 0;
            case "manualEquals" -> i -> { for (int k = 0; k < x.length; k++) if (x[k] != y[k]) return 0; return 1; };
            default -> throw new IllegalArgumentException(kind);
        };
        long acc = 0;
        for (int r = 0; r < 100; r++) acc += b.run(r);
        long best = Long.MAX_VALUE;
        for (int r = 0; r < 50; r++) { long s = System.nanoTime(); acc += b.run(r); best = Math.min(best, System.nanoTime() - s); }
        sink = acc;
        System.out.printf("RESULT %.0f µs%n", best / 1e3);
    }
    static void intrinsics() throws Exception {
        System.out.println("④-2 인트린식 — JIT이 메서드 대신 특별한 기계어를 넣는 것");
        System.out.println("   Long.bitCount × 100만        기본 " + result("JitOpt", "intrinsic", "bitCount") + "  |  인트린식 끔 " + result(DIAG, "-XX:DisableIntrinsic=_bitCount_l", "JitOpt", "intrinsic", "bitCount"));
        System.out.println("   byte[] 1 MiB 비교            Arrays.equals " + result("JitOpt", "intrinsic", "arraysEquals") + "  |  직접 짠 반복문 " + result("JitOpt", "intrinsic", "manualEquals")
                + "  |  Arrays.equals 인트린식 끔 " + result(DIAG, "-XX:DisableIntrinsic=_equalsB,_vectorizedMismatch", "JitOpt", "intrinsic", "arraysEquals"));
        List<String> pi = run(DIAG, "-XX:+PrintIntrinsics", "JitOpt", "intrinsic", "bitCount");
        System.out.println("   -XX:+PrintIntrinsics 예: " + pi.stream().filter(l -> l.contains("bitCount")).map(String::trim).findFirst().orElse("?").replaceAll("\\s+", " "));
    }

    // =============== ⑥ 죽은 코드 ===============
    static void deadChild() {
        long best1 = Long.MAX_VALUE, best2 = Long.MAX_VALUE;
        for (int r = 0; r < 300; r++) {
            long s = System.nanoTime();
            long acc = 0;
            for (int i = 0; i < 1_000_000; i++) acc += (long) Math.sqrt(i) * i;    // 결과를 아무도 안 씀
            best1 = Math.min(best1, System.nanoTime() - s);
            s = System.nanoTime();
            long acc2 = 0;
            for (int i = 0; i < 1_000_000; i++) acc2 += (long) Math.sqrt(i) * i;
            sink = acc2;                                                             // 결과를 씀
            best2 = Math.min(best2, System.nanoTime() - s);
        }
        System.out.printf("RESULT 결과를 버림 %.3f ms · 결과를 씀 %.3f ms%n", best1 / 1e6, best2 / 1e6);
    }
    static void deadCode() throws Exception {
        System.out.println("⑤ 죽은 코드 제거 — sqrt 100만 번의 합, 결과를 안 쓰면");
        System.out.println("   " + result("JitOpt", "dead"));
    }
}
