import java.lang.classfile.*;
import java.lang.classfile.attribute.CodeAttribute;
import java.nio.file.*;
import java.util.*;

/**
 * 15-12 스택 프레임 해부 — -Xss와 재귀 깊이, 지역 변수 수와 프레임 크기, 인터프리터 vs JIT 프레임,
 * 스레드별 스택 크기, StackOverflowError의 스택 트레이스 길이.
 *   javac -d out FrameDemo.java && java -Dstdout.encoding=UTF-8 -cp out FrameDemo
 */
public class FrameDemo {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static int depth;

    // 재귀 세 가지 — 지역 변수가 호출 뒤에도 쓰이게 해서 JIT도 지우지 못하게
    static int r0(int n) { depth++; return r0(n + 1) + 1; }
    static int r10(int n) {
        depth++;
        int a0 = n, a1 = n + 1, a2 = n + 2, a3 = n + 3, a4 = n + 4, a5 = n + 5, a6 = n + 6, a7 = n + 7, a8 = n + 8, a9 = n + 9;
        int r = r10(n + 1);
        return r + a0 + a1 + a2 + a3 + a4 + a5 + a6 + a7 + a8 + a9;
    }
    static int r30(int n) {
        depth++;
        int a0 = n, a1 = n + 1, a2 = n + 2, a3 = n + 3, a4 = n + 4, a5 = n + 5, a6 = n + 6, a7 = n + 7, a8 = n + 8, a9 = n + 9;
        int b0 = n, b1 = n + 1, b2 = n + 2, b3 = n + 3, b4 = n + 4, b5 = n + 5, b6 = n + 6, b7 = n + 7, b8 = n + 8, b9 = n + 9;
        int c0 = n, c1 = n + 1, c2 = n + 2, c3 = n + 3, c4 = n + 4, c5 = n + 5, c6 = n + 6, c7 = n + 7, c8 = n + 8, c9 = n + 9;
        int r = r30(n + 1);
        return r + a0 + a1 + a2 + a3 + a4 + a5 + a6 + a7 + a8 + a9 + b0 + b1 + b2 + b3 + b4 + b5 + b6 + b7 + b8 + b9
                + c0 + c1 + c2 + c3 + c4 + c5 + c6 + c7 + c8 + c9;
    }

    static int measure(String m) {
        depth = 0;
        try {
            switch (m) { case "r0" -> r0(0); case "r10" -> r10(0); default -> r30(0); }
        } catch (StackOverflowError e) { }
        return depth;
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        shapes();
        xss();
        locals();
        warmup();
        threads();
        trace();
        regex();
    }

    // ───────────── ⑦ 재귀하는 라이브러리 — 정규식 ─────────────
    static void regex() {
        System.out.println("⑦ 정규식 엔진도 재귀한다 — \"abab…\"를 패턴 셋에 (이 JVM, 기본 -Xss)");
        for (int n : new int[] { 1000, 5000, 50000 }) {
            String s = "ab".repeat(n / 2);
            StringBuilder sb = new StringBuilder();
            for (String p : new String[] { "(a|b)*", "(?:a|b)*", "[ab]*" }) {
                String r;
                try { r = String.valueOf(java.util.regex.Pattern.compile(p).matcher(s).matches()); } catch (StackOverflowError e) { r = "StackOverflowError"; }
                sb.append(String.format("%-9s %-19s", p, r));
            }
            System.out.printf("   %,6d자  %s%n", n, sb.toString().trim());
        }
    }

    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "once" -> System.out.println(measure(a[1]));
            case "thread" -> {                 // 새 스레드 하나를 stackSize로 만들어 깊이 재기
                long size = Long.parseLong(a[1]);
                int[] out = new int[1];
                Thread t = new Thread(null, () -> out[0] = measure("r0"), "s", size);
                t.start(); t.join();
                System.out.println(out[0]);
            }
            case "repeat" -> { StringBuilder sb = new StringBuilder(); for (int i = 0; i < 6; i++) sb.append(measure(a[1])).append(' '); System.out.println(sb.toString().trim()); }
        }
    }

    // ───────────── ① 세 메서드의 max_locals·max_stack ─────────────
    static void shapes() throws Exception {
        System.out.println("① 세 재귀 메서드의 프레임 설계도 (클래스 파일의 Code 속성)");
        ClassModel cm = ClassFile.of().parse(FrameDemo.class.getResourceAsStream("FrameDemo.class").readAllBytes());
        for (MethodModel mm : cm.methods()) {
            String n = mm.methodName().stringValue();
            if (!n.matches("r\\d+")) continue;
            CodeAttribute c = (CodeAttribute) mm.code().orElseThrow();
            System.out.printf("   %-4s max_locals %2d · max_stack %d · 바이트코드 %3d B%n", n, c.maxLocals(), c.maxStack(), c.codeLength());
        }
    }

    // ───────────── ② -Xss와 깊이 ─────────────
    static void xss() throws Exception {
        System.out.println("② -Xss를 바꾸면 r0의 깊이는 (새 JVM, 첫 시도)");
        System.out.println("   -Xss       인터프리터만(-Xint)   프레임당      기본(JIT 켬)");
        for (String s : new String[] { "256k", "512k", "1m", "2m", "4m" }) {
            int di = Integer.parseInt(one("-Xss" + s, "-Xint", "once", "r0"));
            int dj = Integer.parseInt(one("-Xss" + s, null, "once", "r0"));
            long bytes = (long) (Double.parseDouble(s.replaceAll("[km]", "")) * (s.endsWith("m") ? 1 << 20 : 1 << 10));
            System.out.printf("   %-6s %,14d %12.0f B %,14d%n", s, di, (double) bytes / di, dj);
        }
    }

    // ───────────── ③ 지역 변수 수와 프레임 크기 ─────────────
    static void locals() throws Exception {
        System.out.println("③ 지역 변수가 늘면 (-Xss1m, -Xint, 새 JVM)");
        int[] d = new int[3]; String[] ms = { "r0", "r10", "r30" }; int[] slots = { 1, 12, 32 };
        for (int i = 0; i < 3; i++) d[i] = Integer.parseInt(one("-Xss1m", "-Xint", "once", ms[i]));
        for (int i = 0; i < 3; i++) System.out.printf("   %-4s 지역 슬롯 %2d개 → 깊이 %,6d · 프레임당 %4.0f B%n", ms[i], slots[i], d[i], 1048576.0 / d[i]);
        double per = (1048576.0 / d[2] - 1048576.0 / d[0]) / (slots[2] - slots[0]);
        System.out.printf("   → 지역 슬롯 하나 늘 때마다 프레임이 약 %.1f B 커짐%n", per);
    }

    // ───────────── ④ 같은 JVM에서 여러 번 — JIT 이후 ─────────────
    static void warmup() throws Exception {
        System.out.println("④ 같은 JVM에서 여섯 번 연달아 (-Xss1m) — JIT이 컴파일하면 프레임이 바뀐다");
        for (String m : new String[] { "r0", "r30" }) System.out.printf("   %-4s 기본   : %s%n   %-4s -Xint  : %s%n", m, one("-Xss1m", null, "repeat", m), m, one("-Xss1m", "-Xint", "repeat", m));
    }

    // ───────────── ⑤ 스레드마다 다른 스택 크기 ─────────────
    static void threads() throws Exception {
        System.out.println("⑤ new Thread(그룹, 할 일, 이름, stackSize) — 스레드마다 크기를 따로 (크기마다 새 JVM, -Xss1m -Xint, r0)");
        for (long size : new long[] { 0, 256 << 10, 4 << 20, 64 << 20 })
            System.out.printf("   stackSize %-10s → 깊이 %,9d%n", size == 0 ? "0(기본)" : (size >> 10) + " KiB", Integer.parseInt(one("-Xss1m", "-Xint", "thread", "" + size)));
    }

    // ───────────── ⑥ StackOverflowError의 스택 트레이스 ─────────────
    static void trace() {
        System.out.println("⑥ StackOverflowError를 잡아 보면");
        depth = 0;
        try { r0(0); } catch (StackOverflowError e) {
            System.out.println("   깊이 " + depth + "에서 났지만 getStackTrace().length = " + e.getStackTrace().length + " (MaxJavaStackTraceDepth)");
            System.out.println("   맨 위 두 줄: " + e.getStackTrace()[0] + " / " + e.getStackTrace()[1]);
        }
        System.out.println("   잡은 뒤에도 이 스레드는 계속 실행: measure(r0) = " + (measure("r0") > 0));
    }

    static String one(String xss, String extra, String... args) throws Exception {
        List<String> c = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8", xss));
        if (extra != null) c.add(extra);
        c.addAll(List.of("-cp", System.getProperty("java.class.path"), "FrameDemo"));
        c.addAll(List.of(args));
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).reduce("", (x, y) -> x + y).trim();
        p.waitFor();
        return out;
    }
}
