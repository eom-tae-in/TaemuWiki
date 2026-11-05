import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * 16-08 G1 GC — 리전 크기, 리전 종류의 흐름, '쓰레기 먼저'(표시 뒤 리전별 생존량과 혼합 GC), 멈춤 목표, Humongous 객체, 적응형 IHOP.
 *   javac -d out G1Demo.java && java -Dstdout.encoding=UTF-8 -cp out G1Demo
 */
public class G1Demo {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static double median(List<Double> v) { if (v.isEmpty()) return -1; List<Double> s = new ArrayList<>(v); Collections.sort(s); return s.get(s.size() / 2); }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        regionSize(); flow(); garbageFirst(); pauseGoal(); humongous(); ihop();
    }

    // ① 리전 크기
    static void regionSize() throws Exception {
        System.out.println("① 힙 크기에 따른 리전 크기 (G1HeapRegionSize, 리전 수)");
        StringBuilder sb = new StringBuilder("   ");
        for (String x : new String[] { "256m", "2g", "4g", "16g", "64g", "128g" }) {
            String v = run("-XX:+UseG1GC", "-Xmx" + x, "G1Demo", "region").get(0);
            long rs = Long.parseLong(v), heap = parse(x);
            sb.append(String.format("-Xmx%s → %d MiB × %,d개 · ", x, rs >> 20, heap / rs));
        }
        System.out.println(sb);
    }
    static long parse(String x) { long n = Long.parseLong(x.substring(0, x.length() - 1)); return x.endsWith("g") ? n << 30 : n << 20; }

    // ② 리전 종류의 흐름
    static void flow() throws Exception {
        System.out.println("② 젊은 GC 한 번 전후의 리전 수 (힙 512 MiB, 리전 1 MiB) — gc+heap 로그");
        Path log = Files.createTempFile("fl", ".log");
        run("-XX:+UseG1GC", "-Xmx512m", "-Xlog:gc=info,gc+heap=info:file=" + log, "G1Demo", "press", "3000");
        List<String> lines = Files.readAllLines(log);
        for (String kind : new String[] { "Normal", "Mixed" }) {
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).contains("Pause Young (" + kind + ")") && i > 30) {
                    int id = gcId(lines.get(i));
                    System.out.println("   [" + (kind.equals("Normal") ? "젊은 GC" : "혼합 GC") + "] " + lines.get(i).replaceAll("^\\[.*?\\]\\[.*?\\]\\[.*?\\] ", ""));
                    for (String l : lines) if (gcId(l) == id && l.matches(".*(Eden|Survivor|Old|Humongous) regions.*")) System.out.println("      " + l.replaceAll("^\\[.*?\\]\\[.*?\\]\\[.*?\\] GC\\(\\d+\\) ", ""));
                    break;
                }
            }
        }
    }
    static int gcId(String l) { Matcher m = Pattern.compile("GC\\((\\d+)\\)").matcher(l); return m.find() ? Integer.parseInt(m.group(1)) : -1; }

    // ③ 쓰레기 먼저
    static void garbageFirst() throws Exception {
        System.out.println("③ 동시 표시가 끝난 직후 늙은 리전들의 생존율과, 이어지는 혼합 GC (힙 512 MiB) — gc+liveness, gc+ergo+cset 로그");
        Path log = Files.createTempFile("gf", ".log");
        run("-XX:+UseG1GC", "-Xmx512m", "-Xlog:gc=info,gc+heap=info,gc+liveness=trace,gc+ergo+cset=debug:file=" + log, "G1Demo", "press", "3000");
        List<String> lines = Files.readAllLines(log);
        int markId = -1;
        for (String l : lines) if (l.contains("### PHASE Post-Marking")) { markId = gcId(l); break; }
        List<Double> live = new ArrayList<>();
        Pattern row = Pattern.compile("###\\s+OLD\\s+\\S+\\s+(\\d+)\\s+(\\d+)\\s");
        boolean in = false;
        for (String l : lines) {
            if (l.contains("### PHASE Post-Marking") && gcId(l) == markId) in = true;
            else if (in && l.contains("### SUMMARY")) { System.out.println("   " + l.replaceAll("^.*### SUMMARY\\s+", "요약: ")); break; }
            if (in) { Matcher m = row.matcher(l); if (m.find()) live.add(Long.parseLong(m.group(2)) * 100.0 / Long.parseLong(m.group(1))); }
        }
        Collections.sort(live);
        int[] buckets = new int[5];
        for (double d : live) buckets[(int) Math.min(4, d / 20)]++;
        System.out.printf("   늙은 리전 %d개의 생존율 분포: 0~20%% %d개 · 20~40%% %d개 · 40~60%% %d개 · 60~80%% %d개 · 80~100%% %d개%n", live.size(), buckets[0], buckets[1], buckets[2], buckets[3], buckets[4]);
        for (String l : lines) {
            int id = gcId(l);
            if (id < markId || id > markId + 6) continue;
            if (l.contains("Pruned") || l.contains("collection groups") || l.contains("Finish adding marking candidates to collection set. Initial") || l.contains("Marking candidates exhausted")
                    || l.contains("Pause Young (Prepare Mixed)") || l.contains("Pause Young (Mixed)") || (l.contains("Old regions") && id > markId))
                System.out.println("   " + l.replaceAll("^\\[.*?\\]\\[.*?\\]\\[.*?\\] ", "").replaceAll(", optional threshold.*|, predicted.*", ""));
        }
    }

    // ④ 멈춤 목표
    static void pauseGoal() throws Exception {
        System.out.println("④ 멈춤 목표(MaxGCPauseMillis)를 바꾸면 — 같은 일 4초, 힙 512 MiB (가운데)");
        for (String goal : new String[] { "200", "50", "10", "2" }) {
            Path log = Files.createTempFile("pg", ".log");
            String w = run("-XX:+UseG1GC", "-Xmx512m", "-XX:MaxGCPauseMillis=" + goal, "-Xlog:gc=info,gc+heap=info:file=" + log, "G1Demo", "press", "4000").get(0);
            List<Double> p = new ArrayList<>(); List<Double> eden = new ArrayList<>();
            for (String l : Files.readAllLines(log)) {
                Matcher m = Pattern.compile("Pause Young.* ([0-9.]+)ms").matcher(l); if (m.find()) p.add(Double.parseDouble(m.group(1)));
                Matcher e = Pattern.compile("Eden regions: (\\d+)->").matcher(l); if (e.find()) eden.add(Double.parseDouble(e.group(1)));
            }
            System.out.printf("   목표 %3s ms → 젊은·혼합 GC %3d번 · 멈춤 가운데 %5.2f ms · 최대 %6.2f ms · GC 직전 Eden 리전 가운데 %3.0f개 · 처리한 요청 %s%n", goal, p.size(), median(p),
                    p.stream().mapToDouble(d -> d).max().orElse(-1), median(eden), w);
        }
    }

    // ⑤ Humongous
    static void humongous() throws Exception {
        System.out.println("⑤ 배열 크기별 실제로 차지하는 공간 (리전 1 MiB, 같은 크기 배열 50개를 쥠)");
        for (String l : run("-XX:+UseG1GC", "-Xmx512m", "-XX:G1HeapRegionSize=1m", "G1Demo", "hum")) System.out.println("   " + l);
        Path log = Files.createTempFile("hu", ".log");
        run("-XX:+UseG1GC", "-Xmx512m", "-Xlog:gc=info,gc+heap=info:file=" + log, "G1Demo", "humdie");
        int shown = 0;
        for (String l : Files.readAllLines(log)) if (l.contains("Humongous regions") && shown++ < 3) System.out.println("   (버리는 큰 배열) " + l.replaceAll("^\\[.*?\\]\\[.*?\\]\\[.*?\\] ", ""));
    }

    // ⑥ 적응형 IHOP
    static void ihop() throws Exception {
        System.out.println("⑥ 동시 표시를 언제 시작하나 — 적응형 IHOP (gc+ihop 로그, 힙 512 MiB)");
        Path log = Files.createTempFile("ih", ".log");
        run("-XX:+UseG1GC", "-Xmx512m", "-Xlog:gc+ihop=debug:file=" + log, "G1Demo", "press", "3000");
        List<String> ls = Files.readAllLines(log).stream().filter(l -> l.contains("Adaptive IHOP information (value update)")).toList();
        System.out.println("   기본 시작 문턱 InitiatingHeapOccupancyPercent=45% → 실행하며 다시 계산한 횟수 " + ls.size() + "번");
        Pattern p = Pattern.compile("threshold: (\\d+)B \\(([0-9.]+)\\)");
        List<Double> pct = new ArrayList<>();
        for (String l : ls) { Matcher m = p.matcher(l); if (m.find()) pct.add(Double.parseDouble(m.group(2))); }
        if (!pct.isEmpty()) System.out.printf("   적응형 문턱: 처음 %.1f%% → 가장 낮을 때 %.1f%% · 가장 높을 때 %.1f%% → 마지막 %.1f%%%n", pct.get(0), Collections.min(pct), Collections.max(pct), pct.get(pct.size() - 1));
    }

    // ═════════════ 자식 JVM ═════════════
    static volatile Object sink;
    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "region" -> System.out.println(ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class).getVMOption("G1HeapRegionSize").getValue());
            case "press" -> {                                       // 약 100 MiB를 쥐고, 그중 일부를 계속 새 객체로 바꿈 + 짧게 사는 쓰레기
                Object[] keep = new Object[100_000]; Object[] ring = new Object[4096];
                long end = System.currentTimeMillis() + Long.parseLong(a[1]); int i = 0;
                while (System.currentTimeMillis() < end) {
                    for (int k = 0; k < 100; k++) keep[(i * 7919 + k) % keep.length] = new byte[1000];
                    for (int k = 0; k < 2000; k++) ring[(i + k) & 4095] = new byte[64];
                    i++;
                }
                sink = keep; System.out.println(i);
            }
            case "hum" -> {
                double[] mibs = { 0.49, 0.5, 0.6, 0.99, 1.0, 1.5, 2.0 };
                for (double mib : mibs) {
                    System.gc();
                    long before = used();
                    Object[] hold = new Object[50];
                    int len = (int) Math.round(mib * 1024 * 1024);
                    for (int i = 0; i < 50; i++) hold[i] = new byte[len];
                    long after = used(); sink = hold;
                    double per = (after - before) / 50.0 / 1048576;
                    System.out.printf("byte[%,9d] (%.2f MiB) → 하나당 %.2f MiB 차지 %s%n", len, mib, per, per >= 0.99 ? "← Humongous: 리전 " + Math.round(per) + "개 통째로" : "← 보통 객체(Eden)");
                    hold = null; sink = null;
                }
            }
            case "humdie" -> { for (int i = 0; i < 300; i++) { sink = new byte[600 * 1024]; for (int k = 0; k < 2000; k++) sink = new byte[64]; } }
        }
    }
    static long used() { long s = 0; for (var p : ManagementFactory.getMemoryPoolMXBeans()) if (p.getType() == MemoryType.HEAP) s += p.getUsage().getUsed(); return s; }
}
