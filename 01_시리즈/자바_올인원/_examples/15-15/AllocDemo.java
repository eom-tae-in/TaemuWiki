import java.io.*;
import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;

/**
 * 15-15 객체 생성 과정 — new의 바이트코드, 생성자가 도는 길과 안 도는 길, TLAB 켜기/끄기,
 * 탈출 분석으로 사라지는 할당, 0으로 채우는 비용.
 *   javac -d out AllocDemo.java && java -Dstdout.encoding=UTF-8 -cp out AllocDemo
 */
public class AllocDemo {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static final com.sun.management.ThreadMXBean TMX = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

    static final class Point { final int x, y; Point(int x, int y) { this.x = x; this.y = y; } }
    static Point make() { return new Point(1, 2); }

    static int baseCount, boxCount;
    static class Base { int tag = 7; Base() { baseCount++; } }
    static class Box extends Base implements Serializable, Cloneable {
        int v;
        Box() { boxCount++; v = 1; }
        @Override protected Box clone() throws CloneNotSupportedException { return (Box) super.clone(); }
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        bytecode();
        paths();
        tlab();
        escape();
        zeroing();
        early();
    }

    // ───────────── ⑥ 자바 25: super() 전에 필드 채우기 (JEP 513) ─────────────
    static class Parent { String seen; Parent() { seen = describe(); } String describe() { return "P"; } }
    static class Old extends Parent { int m = 7; String s = "x"; Old() { super(); } @Override String describe() { return m + "/" + s; } }
    static class Early extends Parent { final int m; final String s; Early() { m = 7; s = "x"; super(); } @Override String describe() { return m + "/" + s; } }
    static void early() throws Exception {
        System.out.println("⑥ 부모 생성자가 부른 재정의 메서드가 본 자식 필드");
        System.out.println("   필드 초기값으로(옛 방식)         → " + new Old().seen);
        System.out.println("   super() 앞에서 대입(자바 25)     → " + new Early().seen);
        ClassModel cm = ClassFile.of().parse(AllocDemo.class.getResourceAsStream("AllocDemo$Early.class").readAllBytes());
        MethodModel m = cm.methods().stream().filter(x -> x.methodName().equalsString("<init>")).findFirst().orElseThrow();
        StringBuilder sb = new StringBuilder();
        for (CodeElement e : m.code().orElseThrow()) if (e instanceof Instruction i) sb.append(i.opcode().name().toLowerCase()).append(' ');
        System.out.println("   Early() 바이트코드: " + sb.toString().trim());
    }

    // ───────────── ① new Point(1, 2)의 바이트코드 ─────────────
    static void bytecode() throws Exception {
        System.out.println("① make() { return new Point(1, 2); } 의 바이트코드");
        ClassModel cm = ClassFile.of().parse(AllocDemo.class.getResourceAsStream("AllocDemo.class").readAllBytes());
        MethodModel m = cm.methods().stream().filter(x -> x.methodName().equalsString("make")).findFirst().orElseThrow();
        for (CodeElement e : m.code().orElseThrow()) if (e instanceof Instruction i) System.out.println("   " + i);
    }

    // ───────────── ② 생성자가 도는 길, 안 도는 길 ─────────────
    static void paths() throws Exception {
        System.out.println("② 객체를 얻는 네 가지 길 — Base()·Box() 생성자 호출 횟수 (class Box extends Base)");
        Box b1 = new Box();                                     report("new Box()", b1);
        Box b2 = Box.class.getDeclaredConstructor().newInstance(); report("리플렉션 newInstance()", b2);
        Box b3 = b1.clone();                                    report("clone()", b3);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (ObjectOutputStream oo = new ObjectOutputStream(bo)) { b1.v = 42; oo.writeObject(b1); }
        Box b4;
        try (ObjectInputStream oi = new ObjectInputStream(new ByteArrayInputStream(bo.toByteArray()))) { b4 = (Box) oi.readObject(); }
        report("역직렬화 readObject()", b4);
    }
    static int lb, lx;
    static void report(String how, Box b) {
        System.out.printf("   %-24s Base() %+d · Box() %+d · v=%d tag=%d%n", how, baseCount - lb, boxCount - lx, b.v, b.tag);
        lb = baseCount; lx = boxCount;
    }

    // ───────────── ③ TLAB ─────────────
    static void tlab() throws Exception {
        System.out.println("③ new int[4] 를 스레드마다 2,000만 번 — TLAB 켜기/끄기 (새 JVM, 3번 중 가운데, ns/개)");
        for (String threads : new String[] { "1", "2" }) {
            String on = median("-XX:+UseTLAB", "alloc", threads), off = median("-XX:-UseTLAB", "alloc", threads);
            System.out.printf("   스레드 %s개   TLAB 켬 %6s ns · TLAB 끔 %6s ns%n", threads, on, off);
        }
        List<String> log = run(List.of(JAVA, "-Xlog:gc+tlab=debug", "-cp", cp(), "AllocDemo", "alloc", "1"));
        log.stream().filter(l -> l.contains("TLAB totals")).findFirst().ifPresent(l -> System.out.println("   GC 때 TLAB 통계: " + l.replaceAll("^\\[[^]]*\\]\\[[^]]*\\]\\[[^]]*\\] ?", "").replaceAll("\\s+", " ")));
    }
    static String median(String flag, String... args) throws Exception {
        List<Double> v = new ArrayList<>();
        for (int r = 0; r < 3; r++) {
            List<String> c = new ArrayList<>(List.of(JAVA, flag, "-Xmx256m", "-cp", cp(), "AllocDemo")); c.addAll(List.of(args));
            v.add(Double.parseDouble(run(c).stream().filter(l -> l.matches("[0-9.]+")).findFirst().orElse("-1")));
        }
        Collections.sort(v);
        return String.format("%.1f", v.get(1));
    }

    // ───────────── ④ 탈출 분석 ─────────────
    static int sum(int n) { int s = 0; for (int i = 0; i < n; i++) { Point p = new Point(i, i + 1); s += p.x + p.y; } return s; }
    static void escape() throws Exception {
        System.out.println("④ 메서드 밖으로 나가지 않는 Point — 반복 1번당 할당 바이트 (새 JVM)");
        for (String[] f : new String[][] { { "기본(C2 탈출 분석)" }, { "-XX:-DoEscapeAnalysis", "-XX:-DoEscapeAnalysis" }, { "-Xint", "-Xint" } }) {
            List<String> c = new ArrayList<>(List.of(JAVA)); c.addAll(Arrays.asList(f).subList(1, f.length)); c.addAll(List.of("-cp", cp(), "AllocDemo", "escape"));
            System.out.printf("   %-24s %s%n", f[0], String.join(" ", run(c)));
        }
    }

    // ───────────── ⑤ 0으로 채우기 ─────────────
    static void zeroing() {
        System.out.println("⑤ new long[n] 한 번의 시간 — 크기에 비례 (이 JVM)");
        for (int n : new int[] { 16, 1024, 16_384, 131_072 }) {
            Object[] keep = new Object[64];
            int reps = Math.max(200, 20_000_000 / n);
            for (int w = 0; w < 3; w++) for (int i = 0; i < reps; i++) keep[i & 63] = new long[n];
            long t0 = System.nanoTime();
            for (int i = 0; i < reps; i++) keep[i & 63] = new long[n];
            double ns = (System.nanoTime() - t0) / (double) reps;
            System.out.printf("   long[%,7d] (%,9d B)  %,9.1f ns · 1 KiB당 %.1f ns%n", n, 16 + n * 8L, ns, ns / ((16 + n * 8.0) / 1024));
        }
    }

    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "alloc" -> {
                int threads = Integer.parseInt(a[1]); int n = 20_000_000;
                Thread[] ts = new Thread[threads]; long[] ns = new long[threads];
                for (int t = 0; t < threads; t++) {
                    int id = t;
                    ts[t] = new Thread(() -> {
                        Object[] ring = new Object[1024];
                        for (int i = 0; i < 2_000_000; i++) ring[i & 1023] = new int[4];   // 준비
                        long t0 = System.nanoTime();
                        for (int i = 0; i < n; i++) ring[i & 1023] = new int[4];
                        ns[id] = System.nanoTime() - t0;
                    });
                }
                for (Thread t : ts) t.start();
                for (Thread t : ts) t.join();
                System.out.println(String.format("%.2f", Arrays.stream(ns).average().orElse(0) / n));
            }
            case "escape" -> {
                int s = 0;
                for (int r = 0; r < 200; r++) s += sum(100_000);                       // JIT이 컴파일할 시간
                long b0 = TMX.getCurrentThreadAllocatedBytes(), t0 = System.nanoTime();
                s += sum(10_000_000);
                long b1 = TMX.getCurrentThreadAllocatedBytes(), t1 = System.nanoTime();
                System.out.printf("%.2f B/회 · %.2f ns/회 (%d)%n", (b1 - b0) / 1e7, (t1 - t0) / 1e7, s & 1);
            }
        }
    }

    static String cp() { return System.getProperty("java.class.path"); }
    static List<String> run(List<String> cmd) throws Exception {
        List<String> c = new ArrayList<>(cmd); c.add(1, "-Dstdout.encoding=UTF-8");
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
}
