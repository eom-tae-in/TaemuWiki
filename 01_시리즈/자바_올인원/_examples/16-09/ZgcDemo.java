import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * 16-09 ZGC — 살아 있는 양이 늘어도 멈춤은 그대로, ZGC 한 주기의 단계, 압축 참조가 없는 대가, 읽기 장벽 비용,
 * 할당 지연(Allocation Stall), 가상 주소 공간(옛 다중 매핑).
 *   javac --release 21 -d out ZgcDemo.java && java -Dstdout.encoding=UTF-8 -cp out ZgcDemo
 */
public class ZgcDemo {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String javaBin, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(javaBin, "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up") && !l.contains("warning")).toList();
        p.waitFor();
        return out;
    }
    static double pct(List<Double> v, double q) { if (v.isEmpty()) return -1; List<Double> s = new ArrayList<>(v); Collections.sort(s); return s.get(Math.min(s.size() - 1, (int) (s.size() * q))); }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        pauses(); cycle(); noCompressedOops(); loadBarrier(); stall(); vsz();
    }

    // ① 살아 있는 양 vs 멈춤
    static void pauses() throws Exception {
        System.out.println("① 살아 있는 객체 수를 늘려도 멈춤은? — 노드 n개를 만들어 쥔 뒤(System.gc로 정리), 쓰레기를 4초 만드는 동안만 집계, 힙 3 GiB");
        for (int millions : new int[] { 4, 16, 40 }) {
            StringBuilder sb = new StringBuilder(String.format("   노드 %2d00만 개 :", millions / 1));
            for (String gc : new String[] { "G1", "Z" }) {
                Path log = Files.createTempFile("p", ".log");
                List<String> out = run(java(), "-XX:+Use" + gc + "GC", "-Xms3g", "-Xmx3g", "-Xlog:gc*=info:file=" + log + ":uptime", "ZgcDemo", "live", "" + millions * 100_000);
                double start = out.stream().filter(l -> l.startsWith("START")).mapToDouble(l -> Double.parseDouble(l.split(" ")[1]) / 1000).findFirst().orElse(0);
                List<Double> ps = new ArrayList<>(); double stall = 0;
                for (String l : Files.readAllLines(log)) {
                    Matcher t = Pattern.compile("^\\[([0-9.]+)s\\]").matcher(l); if (!t.find() || Double.parseDouble(t.group(1)) < start) continue;
                    Matcher m = Pattern.compile(" ([0-9.]+)ms$").matcher(l);
                    if (l.contains("Allocation Stall") && m.find()) stall += Double.parseDouble(m.group(1));
                    else if (l.contains("Pause") && m.find()) ps.add(Double.parseDouble(m.group(1)));
                }
                sb.append(String.format("  %s 멈춤 %d번 · 가운데 %.3f ms · 가장 긴 것 %.3f ms%s", gc.equals("Z") ? "ZGC" : "G1", ps.size(), pct(ps, 0.5), pct(ps, 1.0), gc.equals("Z") ? String.format(" · 할당 지연 합 %.0f ms", stall) : ""));
            }
            System.out.println(sb);
        }
    }

    // ② ZGC 한 주기
    static void cycle() throws Exception {
        System.out.println("② ZGC 한 주기(Major)의 단계 — 노드 1,600만 개, 힙 3 GiB, gc+phases 로그");
        Path log = Files.createTempFile("c", ".log");
        run(java(), "-XX:+UseZGC", "-Xms3g", "-Xmx3g", "-Xlog:gc*=info:file=" + log, "ZgcDemo", "live", "16000000");
        List<String> lines = Files.readAllLines(log);
        int major = -1;
        for (String l : lines) if (l.contains("Major Collection") && l.contains("GC(")) { Matcher m = Pattern.compile("GC\\((\\d+)\\)").matcher(l); if (m.find()) { major = Integer.parseInt(m.group(1)); } }
        for (String l : lines) if (l.contains("GC(" + major + ")") && l.contains("[gc,phases") && l.matches(".*(Pause|Concurrent).*ms$")) System.out.println("   " + l.replaceAll("^\\[.*?\\]\\[.*?\\]\\[.*?\\] GC\\(\\d+\\) ", ""));
    }

    // ③ 압축 참조 없음
    static void noCompressedOops() throws Exception {
        System.out.println("③ 같은 데이터가 차지하는 힙 — ZGC는 압축 참조(4바이트 참조)를 못 써요");
        for (String gc : new String[] { "G1", "Z" }) System.out.println("   " + (gc.equals("Z") ? "ZGC" : "G1 ") + " : " + run(java(), "-XX:+Use" + gc + "GC", "-Xmx2g", "ZgcDemo", "size").get(0));
    }

    // ④ 읽기 장벽 비용
    static void loadBarrier() throws Exception {
        System.out.println("④ 참조를 읽어 따라가기 1억 번 — 한 번의 ns (3번 중 가운데)");
        String[][] gcs = { { "Epsilon(장벽 없음)", "-XX:+UnlockExperimentalVMOptions", "-XX:+UseEpsilonGC" }, { "Serial", "-XX:+UseSerialGC" }, { "G1", "-XX:+UseG1GC" }, { "ZGC", "-XX:+UseZGC" }, { "Shenandoah", "-XX:+UseShenandoahGC" } };
        for (String[] g : gcs) {
            List<Double> r = new ArrayList<>();
            for (int k = 0; k < 3; k++) { List<String> args = new ArrayList<>(Arrays.asList(g).subList(1, g.length)); args.addAll(List.of("-Xmx512m", "ZgcDemo", "read")); r.add(Double.parseDouble(run(java(), args.toArray(String[]::new)).get(0))); }
            System.out.printf("   %-18s %.3f ns%n", g[0], pct(r, 0.5));
        }
    }

    // ⑤ 할당 지연
    static void stall() throws Exception {
        System.out.println("⑤ ZGC가 따라잡지 못하면 — 노드 1,600만 개(약 380 MiB)를 빠르게 만들어 쥐고 쓰레기를 4초 (gc 로그의 Allocation Stall)");
        for (String[] c : new String[][] { { "600m", "정리 후" }, { "1g", "정리 후" }, { "3g", "정리 후" }, { "600m", "곧바로" }, { "3g", "곧바로" } }) {
            String heap = c[0];
            Path log = Files.createTempFile("s", ".log");
            List<String> args = new ArrayList<>(List.of("-XX:+UseZGC", "-Xms" + heap, "-Xmx" + heap, "-Xlog:gc*=info:file=" + log, "ZgcDemo", "live", "16000000"));
            if (c[1].equals("곧바로")) args.add("nogc");
            String done = run(java(), args.toArray(String[]::new)).stream().filter(l -> l.startsWith("요청")).findFirst().orElse("?");
            List<Double> st = new ArrayList<>();
            for (String l : Files.readAllLines(log)) { Matcher m = Pattern.compile("Allocation Stall \\(.*?\\) ([0-9.]+)ms").matcher(l); if (m.find()) st.add(Double.parseDouble(m.group(1))); }
            System.out.printf("   힙 %-4s · 만든 뒤 %s → 할당 지연 %3d번 · 합 %7.1f ms · 가장 긴 것 %6.1f ms · %s%n", heap, c[1].equals("곧바로") ? "곧바로 쓰레기" : "System.gc() 후 쓰레기", st.size(), st.stream().mapToDouble(d -> d).sum(), pct(st, 1.0), done);
        }
    }

    // ⑥ 가상 주소 공간
    static void vsz() throws Exception {
        System.out.println("⑥ 힙 4 GiB를 예약했을 때 프로세스의 가상 주소 공간(VmSize) — 옛 ZGC는 힙을 3번 매핑했어요");
        System.out.println("   JDK " + Runtime.version().feature() + " G1  : " + run(java(), "-XX:+UseG1GC", "-Xmx4g", "ZgcDemo", "vsz").get(0));
        System.out.println("   JDK " + Runtime.version().feature() + " ZGC : " + run(java(), "-XX:+UseZGC", "-Xmx4g", "ZgcDemo", "vsz").get(0));
        String j21 = System.getProperty("jdk21");
        if (j21 != null) {
            String jb = Path.of(j21, "bin", "java").toString();
            System.out.println("   JDK 21 ZGC(세대 없음) : " + run(jb, "-XX:+UseZGC", "-Xmx4g", "ZgcDemo", "vsz").get(0));
            System.out.println("   JDK 21 ZGC(세대)      : " + run(jb, "-XX:+UseZGC", "-XX:+ZGenerational", "-Xmx4g", "ZgcDemo", "vsz").get(0));
        }
    }

    // ═════════════ 자식 JVM ═════════════
    static volatile Object sink;
    static final class Node { Node next; long v; }
    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "live" -> {
                int n = Integer.parseInt(a[1]);
                Node head = null; for (int i = 0; i < n; i++) { Node x = new Node(); x.next = head; x.v = i; head = x; }
                if (a.length < 3) System.gc();
                System.out.println("START " + ManagementFactory.getRuntimeMXBean().getUptime());
                Object[] ring = new Object[8192]; long end = System.currentTimeMillis() + 4000; long req = 0;
                while (System.currentTimeMillis() < end) { for (int k = 0; k < 10_000; k++) ring[(int) (req + k) & 8191] = new byte[96]; req++; }
                sink = head; System.out.println("요청 " + req * 10_000 / 1_000_000 + "백만 개 할당");
            }
            case "size" -> {  // 배열과 객체를 따로 재기
                long b0 = used();
                Object[] arr = new Object[10_000_000]; long b1 = used();
                Object[] pairs = new Object[4_000_000]; long b2 = used(); for (int i = 0; i < pairs.length; i++) pairs[i] = new Node(); long b3 = used();
                sink = new Object[] { arr, pairs };
                System.out.printf("Object[1,000만] %.1f MiB · Node(참조 1 + long 1) 400만 개 %.1f MiB(하나당 %.1f 바이트)%n", (b1 - b0) / 1048576.0, (b3 - b2) / 1048576.0, (b3 - b2) / 4_000_000.0);
            }
            case "read" -> {
                Integer[] arr = new Integer[4096]; for (int i = 0; i < arr.length; i++) arr[i] = 1000 + i;
                System.gc();
                double best = 1e9;
                for (int rep = 0; rep < 12; rep++) { long t0 = System.nanoTime(); long s = readAll(arr, 100_000_000); long t1 = System.nanoTime(); if (rep >= 4) best = Math.min(best, (t1 - t0) / 1e8); sink = s; }
                System.out.printf("%.3f%n", best);
            }
            case "vsz" -> {
                for (String l : Files.readAllLines(Path.of("/proc/self/status"))) if (l.startsWith("VmSize")) System.out.println(l.replaceAll("\\s+", " ").replace("VmSize: ", "VmSize ").replace(" kB", "") .trim() + " kB (" + Long.parseLong(l.replaceAll("\\D", "")) / 1024 / 1024 + " GiB)");
            }
        }
    }
    static long refArray(int n) { boolean z = ManagementFactory.getGarbageCollectorMXBeans().get(0).getName().startsWith("ZGC"); return 16 + (long) n * (z ? 8 : 4); }
    static long readAll(Integer[] arr, int n) { long s = 0; int mask = arr.length - 1; for (int i = 0; i < n; i++) s += arr[(i * 7) & mask]; return s; }
    static long used() { System.gc(); long s = 0; for (var p : ManagementFactory.getMemoryPoolMXBeans()) if (p.getType() == MemoryType.HEAP) s += p.getUsage().getUsed(); return s; }
}
