import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * 16-06 Serial·Parallel GC — 기본 GC 고르기(서버급 기계 판정), GC 스레드 수 공식, 같은 일에서 Serial vs Parallel,
 * Parallel의 자동 크기 조절과 목표, GC가 쓰는 네이티브 메모리.
 *   javac -d out SerialParallel.java && java -Dstdout.encoding=UTF-8 -cp out SerialParallel
 */
public class SerialParallel {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static double median(List<Double> v) { if (v.isEmpty()) return 0; List<Double> s = new ArrayList<>(v); Collections.sort(s); return s.get(s.size() / 2); }
    static double sum(List<Double> v) { return v.stream().mapToDouble(d -> d).sum(); }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        pick(); threads(); compare(); adaptive(); footprint();
    }

    // ① 기본 GC 고르기
    static void pick() throws Exception {
        System.out.println("① 아무 옵션 없이 켰을 때 고르는 GC (JDK 25)");
        String[][] cases = { { "CPU 1개", "-XX:ActiveProcessorCount=1" }, { "CPU 2개", "-XX:ActiveProcessorCount=2" }, { "CPU 2개 + 서버급 아님으로 취급", "-XX:ActiveProcessorCount=2", "-XX:+NeverActAsServerClassMachine" } };
        for (String[] c : cases) {
            List<String> args = new ArrayList<>(Arrays.asList(c).subList(1, c.length)); args.addAll(List.of("SerialParallel", "which"));
            System.out.printf("   %-30s → %s%n", c[0], run(args.toArray(String[]::new)).get(0));
        }
    }

    // ② GC 스레드 수
    static void threads() throws Exception {
        System.out.println("② CPU 수에 따른 ParallelGCThreads (Parallel GC)");
        StringBuilder sb = new StringBuilder("   ");
        for (int n : new int[] { 1, 2, 4, 8, 9, 16, 32, 64 }) sb.append("CPU ").append(n).append(" → ").append(run("-XX:+UseParallelGC", "-XX:ActiveProcessorCount=" + n, "SerialParallel", "threads").get(0)).append(" · ");
        System.out.println(sb);
    }

    // ③ 같은 일 비교
    static void compare() throws Exception {
        System.out.println("③ 같은 일 — 끝까지 사는 객체 400만 개 + 쓰레기 약 3 GiB + 끝에 System.gc() 3번 (먼저 System.gc()로 늙은 세대에 넣어 둠, -Xmx1g -Xmn300m 고정, Parallel은 자동 크기 조절 끔, 3번 중 가운데)");
        String[][] cases = { { "Serial", "-XX:+UseSerialGC" }, { "Parallel (GC 스레드 1개)", "-XX:+UseParallelGC", "-XX:-UseAdaptiveSizePolicy", "-XX:ParallelGCThreads=1" },
                { "Parallel (GC 스레드 2개)", "-XX:+UseParallelGC", "-XX:-UseAdaptiveSizePolicy" } };
        for (String shape : new String[] { "array", "list" }) {
        System.out.println(shape.equals("array") ? "   [배열에 담긴 객체 400만 개 — 나눠 훑기 쉬움]" : "   [한 줄로 이어진 연결 리스트 400만 칸 — 나눠 훑을 수 없음]");
        for (String[] c : cases) {
            List<double[]> rs = new ArrayList<>();
            for (int r = 0; r < 3; r++) {
                Path log = Files.createTempFile("cmp", ".log");
                List<String> args = new ArrayList<>(Arrays.asList(c).subList(1, c.length)); args.addAll(List.of("-Xms1g", "-Xmx1g", "-Xmn300m", "-Xlog:gc:file=" + log, "SerialParallel", "work", shape));
                double wall = Double.parseDouble(run(args.toArray(String[]::new)).get(0));
                List<Double> y = new ArrayList<>(), f = new ArrayList<>();
                for (String l : Files.readAllLines(log)) { Matcher m = Pattern.compile("Pause (Young|Full).* ([0-9.]+)ms").matcher(l); if (m.find()) (m.group(1).equals("Young") ? y : f).add(Double.parseDouble(m.group(2))); }
                rs.add(new double[] { wall, y.size(), median(y), sum(y), median(f) });
            }
            rs.sort(Comparator.comparingDouble(x -> x[0]));
            double[] m = rs.get(1);
            System.out.printf("   %-24s 걸린 시간 %5.2f s · 젊은 GC %3.0f번(가운데 %5.2f ms, 합 %6.0f ms) · 전체 GC(가운데) %6.1f ms%n", c[0], m[0], m[1], m[2], m[3], m[4]);
        }
        }
    }

    // ④ Parallel의 자동 크기 조절
    static void adaptive() throws Exception {
        System.out.println("④ Parallel의 자동 크기 조절 — 같은 일에서 Eden 크기가 어떻게 바뀌나 (-Xmx1g)");
        String[][] cases = { { "기본(처리량 목표 GCTimeRatio=99)", "-XX:+UseParallelGC" }, { "MaxGCPauseMillis=5", "-XX:+UseParallelGC", "-XX:MaxGCPauseMillis=5" }, { "UseAdaptiveSizePolicy 끔", "-XX:+UseParallelGC", "-XX:-UseAdaptiveSizePolicy" } };
        for (String[] c : cases) {
            Path log = Files.createTempFile("ad", ".log");
            List<String> args = new ArrayList<>(Arrays.asList(c).subList(1, c.length)); args.addAll(List.of("-Xmx1g", "-Xlog:gc*=info:file=" + log, "SerialParallel", "work", "array"));
            run(args.toArray(String[]::new));
            List<Long> eden = new ArrayList<>(); List<Double> y = new ArrayList<>();
            for (String l : Files.readAllLines(log)) {
                Matcher m = Pattern.compile("Eden: \\d+K\\((\\d+)K\\)->").matcher(l); if (m.find()) eden.add(Long.parseLong(m.group(1)) / 1024);
                Matcher p = Pattern.compile("Pause Young.* ([0-9.]+)ms").matcher(l); if (p.find()) y.add(Double.parseDouble(p.group(1)));
            }
            System.out.printf("   %-32s Eden 처음 %4d MiB → 마지막 %4d MiB(최대 %4d) · 젊은 GC %3d번 · 가운데 %5.2f ms%n", c[0], eden.isEmpty() ? -1 : eden.get(0), eden.isEmpty() ? -1 : eden.get(eden.size() - 1),
                    eden.stream().mapToLong(x -> x).max().orElse(-1), y.size(), median(y));
        }
    }

    // ⑤ GC의 네이티브 메모리
    static void footprint() throws Exception {
        System.out.println("⑤ 빈 프로그램이 GC 자료구조에 쓰는 네이티브 메모리 (-Xmx1g, NMT 'GC' 항목, committed)");
        String[][] gcs = { { "Serial", "-XX:+UseSerialGC" }, { "Parallel", "-XX:+UseParallelGC" }, { "G1", "-XX:+UseG1GC" }, { "ZGC", "-XX:+UseZGC" }, { "Shenandoah", "-XX:+UseShenandoahGC" } };
        StringBuilder sb = new StringBuilder("   ");
        for (String[] g : gcs) {
            List<String> out = run(g[1], "-Xmx1g", "-XX:NativeMemoryTracking=summary", "-XX:+UnlockDiagnosticVMOptions", "-XX:+PrintNMTStatistics", "SerialParallel", "idle");
            for (String l : out) { Matcher m = Pattern.compile("^-\\s+GC \\(reserved=(\\d+), committed=(\\d+)\\)").matcher(l.trim()); if (m.find()) sb.append(g[0]).append(String.format(" %.1f MiB · ", Long.parseLong(m.group(2)) / 1048576.0)); }
        }
        System.out.println(sb);
    }

    // ═════════════ 자식 JVM ═════════════
    static volatile Object sink;
    static final class Node { Node next; long v; }
    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "which" -> {
                String gc = ManagementFactory.getGarbageCollectorMXBeans().get(0).getName();
                System.out.println(gc.equals("Copy") ? "Serial" : gc.startsWith("G1") ? "G1" : gc.startsWith("PS") ? "Parallel" : gc);
            }
            case "threads" -> System.out.println(ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).getVMOption("ParallelGCThreads").getValue());
            case "work" -> {
                long t0 = System.nanoTime();
                Object keep;
                if (a[1].equals("list")) { Node head = null; for (int i = 0; i < 4_000_000; i++) { Node n = new Node(); n.next = head; head = n; } keep = head; }
                else { Node[] arr = new Node[4_000_000]; for (int i = 0; i < arr.length; i++) arr[i] = new Node(); keep = arr; }
                System.gc();                                                                       // 살아 있는 객체를 먼저 늙은 세대로
                Object[] ring = new Object[8192]; long s = 0;
                for (int r = 0; r < 40_000_000; r++) { byte[] g = new byte[64]; g[r & 63] = (byte) r; ring[r & 8191] = g; s += g[(r + 1) & 63]; }
                for (int i = 0; i < 3; i++) System.gc();
                sink = keep;
                System.out.printf("%.3f%n", (System.nanoTime() - t0) / 1e9);
                if (s == 42) System.out.println();
            }
            case "idle" -> { }
        }
    }
}
