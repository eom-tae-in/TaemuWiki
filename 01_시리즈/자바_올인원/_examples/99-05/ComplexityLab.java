import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntFunction;
import java.util.stream.Stream;

/**
 * 99-05 자료구조·컬렉션 시간복잡도 치트시트 실습: 크기 n을 10배씩 키우며 연산 하나의 시간을 재서 복잡도를 "기울기"로 확인해요.
 * 실행: java -Dstdout.encoding=UTF-8 ComplexityLab.java   (약 60초, work/는 끝나면 지워요)
 * 난수(SplittableRandom)는 찾을 키를 고르는 데만 써요. 결과를 맞히지 않아요.
 */
public class ComplexityLab {
    static final Path WORK = Path.of("work");
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static volatile long sink;

    /** n을 받아 "연산 하나에 걸린 평균 ns"를 돌려주는 실험 */
    interface Probe { double nsPerOp(int n); }

    record Op(String name, String theory, int maxN, Probe probe) {}

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("mem")) { memory(); return; }
        deleteWork();
        Files.createDirectories(WORK);
        try {
            timing();
            memoryRuns();
        } finally {
            deleteWork();
        }
    }

    // ───────────── ① 시간: n을 10배씩 ─────────────
    static void timing() {
        List<Op> ops = List.of(
                new Op("ArrayList.get(무작위 i)", "O(1)", 1_000_000, n -> { List<Integer> l = list(n); int[] idx = idx(n); return per(idx.length, () -> { long s = 0; for (int i : idx) s += l.get(i); return s; }); }),
                new Op("ArrayList.add(끝)", "O(1)*", 1_000_000, n -> per(n, () -> { List<Integer> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(i); return l.size(); })),
                new Op("ArrayList.add(0, x)", "O(n)", 100_000, n -> { List<Integer> l = list(n); return per(1000, () -> { for (int i = 0; i < 1000; i++) l.add(0, i); for (int i = 0; i < 1000; i++) l.remove(0); return l.size(); }) / 2; }),
                new Op("ArrayList.contains(없는 값)", "O(n)", 100_000, n -> { List<Integer> l = list(n); return per(100, () -> { long s = 0; for (int i = 0; i < 100; i++) s += l.contains(-1 - i) ? 1 : 0; return s; }); }),
                new Op("LinkedList.get(n/2)", "O(n)", 100_000, n -> { List<Integer> l = new LinkedList<>(list(n)); return per(100, () -> { long s = 0; for (int i = 0; i < 100; i++) s += l.get(n / 2); return s; }); }),
                new Op("LinkedList.addFirst+removeFirst", "O(1)", 1_000_000, n -> { LinkedList<Integer> l = new LinkedList<>(list(n)); return per(100_000, () -> { for (int i = 0; i < 100_000; i++) { l.addFirst(i); l.removeFirst(); } return l.size(); }); }),
                new Op("ArrayDeque.addFirst+pollFirst", "O(1)", 1_000_000, n -> { ArrayDeque<Integer> d = new ArrayDeque<>(list(n)); return per(100_000, () -> { for (int i = 0; i < 100_000; i++) { d.addFirst(i); d.pollFirst(); } return d.size(); }); }),
                new Op("HashMap.get(있는 키)", "O(1)", 1_000_000, n -> { HashMap<Integer, Integer> m = new HashMap<>(); for (int i = 0; i < n; i++) m.put(i * 7, i); int[] idx = idx(n); return per(idx.length, () -> { long s = 0; for (int i : idx) s += m.get(i * 7); return s; }); }),
                new Op("HashSet.contains", "O(1)", 1_000_000, n -> { HashSet<Integer> m = new HashSet<>(); for (int i = 0; i < n; i++) m.add(i * 7); int[] idx = idx(n); return per(idx.length, () -> { long s = 0; for (int i : idx) s += m.contains(i * 7) ? 1 : 0; return s; }); }),
                new Op("TreeMap.get(있는 키)", "O(log n)", 1_000_000, n -> { TreeMap<Integer, Integer> m = new TreeMap<>(); for (int i = 0; i < n; i++) m.put(i * 7, i); int[] idx = idx(n); return per(idx.length, () -> { long s = 0; for (int i : idx) s += m.get(i * 7); return s; }); }),
                new Op("TreeMap.put(새 키)", "O(log n)", 1_000_000, n -> per(n, () -> { TreeMap<Integer, Integer> m = new TreeMap<>(); SplittableRandom r = new SplittableRandom(5); for (int i = 0; i < n; i++) m.put(r.nextInt(), i); return m.size(); })),
                new Op("PriorityQueue.offer+poll", "O(log n)", 1_000_000, n -> { PriorityQueue<Integer> q = new PriorityQueue<>(list(n)); SplittableRandom r = new SplittableRandom(9); return per(100_000, () -> { for (int i = 0; i < 100_000; i++) { q.offer(r.nextInt(n)); q.poll(); } return q.size(); }); }),
                new Op("Collections.sort(무작위)÷n", "O(log n)", 1_000_000, n -> { SplittableRandom r = new SplittableRandom(3); List<Integer> base = new ArrayList<>(); for (int i = 0; i < n; i++) base.add(r.nextInt()); return per(n, () -> { List<Integer> c = new ArrayList<>(base); Collections.sort(c); return c.get(0); }); }),
                new Op("CopyOnWriteArrayList.add", "O(n)", 100_000, n -> { CopyOnWriteArrayList<Integer> l = new CopyOnWriteArrayList<>(list(n)); return per(200, () -> { for (int i = 0; i < 200; i++) l.add(i); return l.size(); }); }));
        int[] sizes = {1_000, 10_000, 100_000, 1_000_000};
        System.out.println("① 연산 하나의 평균 시간(ns, 5번 중 최소)과 n을 10배 키울 때 늘어난 정도 — 기울기 ≈ 0이면 O(1), ≈ 1이면 O(n)");
        System.out.printf("  %-34s %-9s %10s %10s %10s %10s   %s%n", "연산", "이론", "n=1천", "n=1만", "n=10만", "n=100만", "기울기(마지막 두 크기)");
        for (Op op : ops) {
            for (int k = 0; k < 3; k++) op.probe.nsPerOp(Math.min(10_000, op.maxN));     // 데우기(JIT)
            List<Double> ts = new ArrayList<>();
            StringBuilder row = new StringBuilder();
            for (int n : sizes) {
                if (n > op.maxN) { row.append(String.format(" %10s", "-")); continue; }
                double best = Double.MAX_VALUE;
                for (int k = 0; k < 5; k++) best = Math.min(best, op.probe.nsPerOp(n));
                ts.add(best);
                row.append(String.format(" %10.1f", best));
            }
            int m = ts.size();
            double slope = Math.log(ts.get(m - 1) / ts.get(m - 2)) / Math.log(10);
            System.out.printf("  %-34s %-9s%s   %+.2f%n", op.name, op.theory, row, slope);
        }
    }

    static List<Integer> list(int n) { List<Integer> l = new ArrayList<>(n); for (int i = 0; i < n; i++) l.add(i); return l; }

    static int[] idx(int n) { SplittableRandom r = new SplittableRandom(42); int[] a = new int[100_000]; for (int i = 0; i < a.length; i++) a[i] = r.nextInt(n); return a; }

    interface Body { long run(); }

    static double per(int ops, Body b) {
        long t = System.nanoTime();
        sink = b.run();
        return (System.nanoTime() - t) / (double) ops;
    }

    // ───────────── ② 메모리: 원소 하나에 몇 바이트 ─────────────
    static void memoryRuns() throws Exception {
        System.out.println("② 원소 100만 개를 담을 때 원소 하나에 드는 힙(바이트, 자식 JVM, -Xmx1g, Integer는 모두 서로 다른 객체)");
        for (List<String> opts : List.of(List.of("-XX:-UseCompactObjectHeaders"), List.of("-XX:+UseCompactObjectHeaders"))) {
            List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8", "-Xmx1g", "-XX:+UseSerialGC"));
            cmd.addAll(opts);
            Path cls = WORK.resolve("classes");
            Files.createDirectories(cls);
            StringWriter sw = new StringWriter();
            java.util.spi.ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(sw), new PrintWriter(sw), "-d", cls.toString(), "ComplexityLab.java");
            cmd.addAll(List.of("-cp", cls.toString(), "ComplexityLab", "mem"));
            ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
            pb.environment().remove("JAVA_TOOL_OPTIONS");
            Process p = pb.start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            p.waitFor();
            System.out.printf("  %-30s %s%n", opts.get(0).contains("+") ? "압축 객체 헤더 켬(25, JEP 519)" : "기본(압축 헤더 끔)", out);
        }
    }

    static void memory() {
        int n = 1_000_000;
        List<String> rows = new ArrayList<>();
        rows.add(measure("int[]", n, k -> new int[k]));
        rows.add(measure("BitSet(n비트)", n, k -> { BitSet b = new BitSet(k); b.set(k - 1); return b; }));
        rows.add(measure("Integer[]", n, k -> { Integer[] a = new Integer[k]; for (int i = 0; i < k; i++) a[i] = Integer.valueOf(i + 1000); return a; }));
        rows.add(measure("ArrayList<Integer>", n, k -> { List<Integer> l = new ArrayList<>(k); for (int i = 0; i < k; i++) l.add(i + 1000); return l; }));
        rows.add(measure("ArrayDeque<Integer>", n, k -> { ArrayDeque<Integer> l = new ArrayDeque<>(k); for (int i = 0; i < k; i++) l.add(i + 1000); return l; }));
        rows.add(measure("LinkedList<Integer>", n, k -> { List<Integer> l = new LinkedList<>(); for (int i = 0; i < k; i++) l.add(i + 1000); return l; }));
        rows.add(measure("HashSet<Integer>", n, k -> { HashSet<Integer> s = new HashSet<>(); for (int i = 0; i < k; i++) s.add(i + 1000); return s; }));
        rows.add(measure("HashMap<Integer,Integer>", n, k -> { HashMap<Integer, Integer> m = new HashMap<>(); for (int i = 0; i < k; i++) m.put(i + 1000, i + 1000); return m; }));
        rows.add(measure("TreeMap<Integer,Integer>", n, k -> { TreeMap<Integer, Integer> m = new TreeMap<>(); for (int i = 0; i < k; i++) m.put(i + 1000, i + 1000); return m; }));
        System.out.println(String.join(" · ", rows));
    }

    static Object keep;

    static String measure(String name, int n, IntFunction<Object> make) {
        long before = used();
        keep = make.apply(n);
        long after = used();
        double per = (after - before) / (double) n;
        String s = name.startsWith("BitSet") ? String.format("%s %.3f", name, per) : String.format("%s %.1f", name, per);
        keep = null;
        used();
        return s;
    }

    static long used() {
        for (int i = 0; i < 3; i++) System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    static void deleteWork() throws IOException {
        if (!Files.exists(WORK)) return;
        try (Stream<Path> w = Files.walk(WORK)) {
            for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        }
    }
}
