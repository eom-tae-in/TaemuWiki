import java.nio.file.*;
import java.util.*;
import java.util.function.LongBinaryOperator;

/**
 * 17-01 인터프리터와 JIT — 같은 코드를 인터프리터만 / C1만 / C2만 / 계층형(기본)으로 돌려 보고, 데우기 곡선,
 * 같은 행렬 곱을 C(gcc)와 비교, 실행 중에 정해지는 호출을 JIT이 인라인하는 모습, JVM 시작 비용을 재요.
 *   javac -d out JitIntro.java && java -Dstdout.encoding=UTF-8 -cp out JitIntro
 *   (C 비교: cd c && gcc -O2 matmul.c -o matmul && gcc -O2 dispatch.c -o dispatch)
 */
public class JitIntro {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static List<String> exec(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static volatile long sink;

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        modes();
        curve();
        versusC();
        dispatch();
        startup();
    }

    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "matmul" -> matmulRuns(Integer.parseInt(a[1]));
            case "dispatch" -> dispatchRun(Integer.parseInt(a[1]));
            case "hello" -> System.out.println("hello");
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    // ---------- 행렬 곱 ----------
    static final int N = 256;
    static final double[] A = new double[N * N], B = new double[N * N], C = new double[N * N];
    static void mul() {
        for (int i = 0; i < N; i++)
            for (int k = 0; k < N; k++) {
                double aik = A[i * N + k];
                for (int j = 0; j < N; j++) C[i * N + j] += aik * B[k * N + j];
            }
    }
    static void matmulRuns(int rounds) {
        for (int i = 0; i < N * N; i++) { A[i] = (i % 7) * 0.5; B[i] = (i % 5) * 0.25; }
        StringBuilder sb = new StringBuilder();
        double best = Double.MAX_VALUE, first = 0, total = 0;
        for (int r = 0; r < rounds; r++) {
            Arrays.fill(C, 0);
            long s = System.nanoTime();
            mul();
            double ms = (System.nanoTime() - s) / 1e6;
            total += ms;
            if (r == 0) first = ms;
            best = Math.min(best, ms);
            sb.append(String.format(r == 0 ? "%.1f" : " %.1f", ms));
        }
        double sum = 0;
        for (double v : C) sum += v;
        System.out.printf("RESULT first=%.2f best=%.2f total=%.1f sum=%.1f curve=%s%n", first, best, total, sum, sb);
    }

    static Map<String, String> parse(List<String> out) {
        Map<String, String> m = new HashMap<>();
        out.stream().filter(l -> l.startsWith("RESULT")).findFirst().ifPresent(l -> {
            String rest = l.substring(7);
            int ci = rest.indexOf("curve=");
            for (String kv : rest.substring(0, ci).trim().split(" ")) { String[] p = kv.split("="); m.put(p[0], p[1]); }
            m.put("curve", rest.substring(ci + 6));
        });
        return m;
    }

    // ① 실행 방식별
    static void modes() throws Exception {
        System.out.println("① 같은 행렬 곱(256×256 double, 1,677만 번 곱셈·덧셈)을 실행 방식만 바꿔서");
        String[][] cfg = { { "인터프리터만 (-Xint)", "-Xint" }, { "C1만 (TieredStopAtLevel=1)", "-XX:TieredStopAtLevel=1" }, { "C2만 (-TieredCompilation)", "-XX:-TieredCompilation" },
                { "계층형 C1+C2 (기본)", "-XX:+TieredCompilation" } };
        for (String[] c : cfg) {
            int rounds = c[1].equals("-Xint") ? 3 : 30;
            Map<String, String> m = parse(run(c[1], "JitIntro", "matmul", String.valueOf(rounds)));
            System.out.printf("   %-26s 첫 번째 %8.1f ms · 가장 빠른 %7.2f ms · %d번 합계 %8.1f ms%n", c[0], Double.parseDouble(m.get("first")), Double.parseDouble(m.get("best")), rounds,
                    Double.parseDouble(m.get("total")));
        }
    }

    // ② 데우기 곡선
    static void curve() throws Exception {
        System.out.println("② 기본 설정의 데우기 곡선 — 행렬 곱 한 번씩 걸린 시간(ms), 처음 12번");
        Map<String, String> m = parse(run("JitIntro", "matmul", "12"));
        System.out.println("   " + m.get("curve"));
        List<String> pc = run("-XX:+PrintCompilation", "JitIntro", "matmul", "12");
        System.out.println("   같은 실행의 -XX:+PrintCompilation 중 mul 관련 줄:");
        pc.stream().filter(l -> l.contains("JitIntro::mul")).forEach(l -> System.out.println("     " + l.trim().replaceAll("\\s+", " ")));
    }

    // ③ C와 비교
    static void versusC() throws Exception {
        System.out.println("③ 같은 행렬 곱을 C로(gcc 13)");
        Path c = Path.of("c");
        if (Files.exists(c.resolve("matmul.c"))) {
            exec("gcc", "-O2", "c/matmul.c", "-o", "c/matmul");
            exec("gcc", "-O3", "-march=native", "c/matmul.c", "-o", "c/matmul3");
            System.out.println("   gcc -O2                 " + exec("c/matmul").get(0));
            System.out.println("   gcc -O3 -march=native   " + exec("c/matmul3").get(0));
            Map<String, String> m = parse(run("JitIntro", "matmul", "30"));
            System.out.printf("   자바(JDK 25, 기본)      matmul 첫 번째 %.2f ms · 가장 빠른 %.2f ms · 합 %s%n", Double.parseDouble(m.get("first")), Double.parseDouble(m.get("best")), m.get("sum"));
        } else System.out.println("   (c 폴더가 없어 건너뜀)");
    }

    // ④ 실행 중에 정해지는 호출
    static final LongBinaryOperator[] OPS = { (x, y) -> x + y, (x, y) -> x - y, (x, y) -> x ^ y };
    static void dispatchRun(int which) {
        LongBinaryOperator op = OPS[which];                // 실행할 때 정해짐
        double best = Double.MAX_VALUE;
        long acc = 0;
        for (int r = 0; r < 10; r++) {
            long s = System.nanoTime();
            for (long i = 0; i < 200_000_000L; i++) acc = op.applyAsLong(acc, i);
            best = Math.min(best, (System.nanoTime() - s) / 1e6);
        }
        System.out.printf("RESULT best=%.1f ns=%.2f acc=%d curve=-%n", best, best * 1e6 / 2e8, acc);
    }
    static void dispatch() throws Exception {
        System.out.println("④ 실행할 때 고른 연산을 2억 번 — 인터페이스 호출(자바) vs 함수 포인터(C)");
        Map<String, String> j = parse(run("JitIntro", "dispatch", "0"));
        System.out.printf("   자바 LongBinaryOperator   가장 빠른 %s ms (%s ns/번)%n", j.get("best"), j.get("ns"));
        Map<String, String> j2 = parse(run("-XX:-Inline", "JitIntro", "dispatch", "0"));
        System.out.printf("   자바, 인라이닝 끔(-XX:-Inline) 가장 빠른 %s ms (%s ns/번)%n", j2.get("best"), j2.get("ns"));
        if (Files.exists(Path.of("c/dispatch.c"))) {
            exec("gcc", "-O2", "c/dispatch.c", "-o", "c/dispatch");
            System.out.println("   C 함수 포인터(gcc -O2)    " + exec("c/dispatch", "0").get(0));
        }
    }

    // ⑤ 시작 비용
    static void startup() throws Exception {
        System.out.println("⑤ 시작 비용 — Hello 한 줄 찍고 끝나는 프로그램, 5번 중 가장 빠른 것");
        double best = Double.MAX_VALUE, bestX = Double.MAX_VALUE;
        for (int i = 0; i < 5; i++) {
            long s = System.nanoTime(); run("JitIntro", "hello"); best = Math.min(best, (System.nanoTime() - s) / 1e6);
            s = System.nanoTime(); run("-Xshare:off", "JitIntro", "hello"); bestX = Math.min(bestX, (System.nanoTime() - s) / 1e6);
        }
        System.out.printf("   자바 hello: %.0f ms (CDS 끄면 %.0f ms)%n", best, bestX);
        Path hc = Path.of("c/hello.c");
        Files.writeString(hc, "#include <stdio.h>\nint main(void){puts(\"hello\");return 0;}\n");
        exec("gcc", "-O2", "c/hello.c", "-o", "c/hello");
        double bc = Double.MAX_VALUE;
        for (int i = 0; i < 5; i++) { long s = System.nanoTime(); exec("c/hello"); bc = Math.min(bc, (System.nanoTime() - s) / 1e6); }
        System.out.printf("   C hello: %.1f ms%n", bc);
    }
}
