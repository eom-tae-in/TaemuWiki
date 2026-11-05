import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * 16-10 Shenandoah·Epsilon과 GC 선택 — Shenandoah 한 주기, 압축 참조, 퇴화 GC, Epsilon, 같은 일을 여섯 GC로, 시작 비용.
 *   javac -d out GcChoice.java && java -Dstdout.encoding=UTF-8 -cp out GcChoice
 */
public class GcChoice {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static double pct(List<Double> v, double q) { if (v.isEmpty()) return 0; List<Double> s = new ArrayList<>(v); Collections.sort(s); return s.get(Math.min(s.size() - 1, (int) (s.size() * q))); }
    static final String[][] GCS = { { "Serial", "-XX:+UseSerialGC" }, { "Parallel", "-XX:+UseParallelGC" }, { "G1", "-XX:+UseG1GC" }, { "ZGC", "-XX:+UseZGC" },
            { "Shenandoah", "-XX:+UseShenandoahGC" }, { "Shenandoah 세대", "-XX:+UseShenandoahGC", "-XX:ShenandoahGCMode=generational" } };

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        shenCycle(); sizes(); degenerated(); epsilon(); compare(); startup();
    }

    // ① Shenandoah 한 주기
    static void shenCycle() throws Exception {
        System.out.println("① Shenandoah 한 주기 — 살아 있는 약 100 MiB, 힙 1 GiB (첫 주기의 gc 로그)");
        Path log = Files.createTempFile("sh", ".log");
        run("-XX:+UseShenandoahGC", "-Xmx1g", "-Xlog:gc=info:file=" + log, "GcChoice", "press", "2000", "100000");
        for (String l : Files.readAllLines(log)) if (l.contains("GC(1) ") && l.matches(".*(Pause|Concurrent marking \\(|Concurrent evacuation|Concurrent update references).*ms$") && !l.contains("roots"))
            System.out.println("   " + l.replaceAll("^\\[.*?\\]\\[.*?\\]\\[.*?\\] GC\\(\\d+\\) ", ""));
    }

    // ② 압축 참조
    static void sizes() throws Exception {
        System.out.println("② 같은 데이터가 차지하는 힙 (Object[1,000만] · 참조 1개 + long 1개 객체 400만 개)");
        for (String[] g : new String[][] { { "G1", "-XX:+UseG1GC" }, { "Shenandoah", "-XX:+UseShenandoahGC" }, { "ZGC", "-XX:+UseZGC" } })
            System.out.printf("   %-11s %s%n", g[0], run(g[1], "-Xmx2g", "GcChoice", "size").get(0));
    }

    // ③ 퇴화 GC
    static void degenerated() throws Exception {
        System.out.println("③ Shenandoah가 따라잡지 못하면 — 살아 있는 약 100 MiB를 계속 바꾸며 쓰레기 4초");
        for (String heap : new String[] { "200m", "256m", "1g" }) {
            Path log = Files.createTempFile("dg", ".log");
            String done = run("-XX:+UseShenandoahGC", "-Xmx" + heap, "-Xlog:gc=info:file=" + log, "GcChoice", "press", "4000", "100000").get(0);
            int deg = 0, full = 0; List<Double> dms = new ArrayList<>();
            for (String l : Files.readAllLines(log)) {
                Matcher m = Pattern.compile("Pause Degenerated GC.* ([0-9.]+)ms").matcher(l); if (m.find()) { deg++; dms.add(Double.parseDouble(m.group(1))); }
                if (l.contains("Pause Full")) full++;
            }
            System.out.printf("   힙 %-4s → 퇴화 GC %3d번(가장 긴 것 %.1f ms) · 전체 GC %d번 · 처리 %s%n", heap, deg, pct(dms, 1.0), full, done);
        }
    }

    // ④ Epsilon
    static void epsilon() throws Exception {
        System.out.println("④ Epsilon — 할당만 하고 치우지 않음 (쓰레기 2 GiB 할당)");
        for (String[] g : new String[][] { { "Epsilon -Xmx3g", "-XX:+UnlockExperimentalVMOptions", "-XX:+UseEpsilonGC", "-Xms3g", "-Xmx3g" }, { "G1      -Xmx3g", "-XX:+UseG1GC", "-Xms3g", "-Xmx3g" },
                { "Epsilon -Xmx3g + AlwaysPreTouch", "-XX:+UnlockExperimentalVMOptions", "-XX:+UseEpsilonGC", "-Xms3g", "-Xmx3g", "-XX:+AlwaysPreTouch" },
                { "Epsilon -Xmx1g", "-XX:+UnlockExperimentalVMOptions", "-XX:+UseEpsilonGC", "-Xms1g", "-Xmx1g" } }) {
            List<String> args = new ArrayList<>(Arrays.asList(g).subList(1, g.length)); args.addAll(List.of("GcChoice", "alloc"));
            List<String> out = run(args.toArray(String[]::new));
            System.out.printf("   %-32s → %s%n", g[0], String.join(" / ", out.stream().filter(l -> !l.isBlank()).limit(2).toList()));
        }
    }

    // ⑤ 같은 일, 여섯 GC
    static void compare() throws Exception {
        System.out.println("⑤ 같은 일 — 살아 있는 약 300 MiB(매초 일부 교체) + 요청 쓰레기, 6초, -Xms1g -Xmx1g, CPU 2개 (3번 중 처리량 가운데)");
        System.out.println("   GC              처리(백만 요청)  프로세스 CPU   멈춤 수  멈춤 가운데   가장 긴 멈춤   지연·퇴화·전체  할당 속도 조절(pacing)  최대 RSS");
        for (String[] g : GCS) {
            List<String[]> rows = new ArrayList<>();
            for (int r = 0; r < 3; r++) {
                Path log = Files.createTempFile("cmp", ".log");
                List<String> args = new ArrayList<>(Arrays.asList(g).subList(1, g.length)); args.addAll(List.of("-Xms1g", "-Xmx1g", "-Xlog:gc*=info,gc+stats=info:file=" + log, "GcChoice", "service"));
                String[] res = run(args.toArray(String[]::new)).get(0).split(" ");
                List<Double> ps = new ArrayList<>(); int bad = 0; long pacing = 0;
                for (String l : Files.readAllLines(log)) {
                    Matcher pc = Pattern.compile("Pacing\\s+(\\d+) us").matcher(l); if (pc.find()) pacing = Math.max(pacing, Long.parseLong(pc.group(1)));
                    Matcher m = Pattern.compile(" ([0-9.]+)ms$").matcher(l);
                    if (l.contains("Allocation Stall") || l.contains("Degenerated") || l.contains("Pause Full")) bad++;
                    if (l.contains("Pause") && !l.contains("[gc,start") && m.find()) ps.add(Double.parseDouble(m.group(1)));
                }
                rows.add(new String[] { res[0], res[1], res[2], "" + ps.size(), String.format("%.2f", pct(ps, 0.5)), String.format("%.2f", pct(ps, 1.0)), "" + bad, pacing == 0 ? "-" : String.format("%.1f s", pacing / 1e6) });
            }
            rows.sort(Comparator.comparingDouble(x -> Double.parseDouble(x[0])));
            String[] m = rows.get(1);
            System.out.printf("   %-15s %8s        %6s s      %5s    %7s ms   %8s ms   %6s        %8s        %s MiB%n", g[0], m[0], m[1], m[3], m[4], m[5], m[6], m[7], m[2]);
        }
    }

    // ⑥ 시작 비용
    static void startup() throws Exception {
        System.out.println("⑥ 빈 프로그램을 띄우는 비용 — 시작~끝 시간(5번 중 가운데), 최대 RSS");
        StringBuilder sb = new StringBuilder("   ");
        List<String[]> all = new ArrayList<>(List.of(GCS)); all.add(new String[] { "Epsilon", "-XX:+UnlockExperimentalVMOptions", "-XX:+UseEpsilonGC" });
        for (String[] g : all) {
            if (g[0].equals("Shenandoah 세대")) continue;
            List<Double> t = new ArrayList<>(); String rss = "";
            for (int r = 0; r < 5; r++) {
                List<String> args = new ArrayList<>(Arrays.asList(g).subList(1, g.length)); args.addAll(List.of("-Xmx1g", "GcChoice", "idle"));
                long t0 = System.nanoTime(); rss = run(args.toArray(String[]::new)).get(0); t.add((System.nanoTime() - t0) / 1e6);
            }
            sb.append(String.format("%s %.0f ms·%s MiB · ", g[0], pct(t, 0.5), rss));
        }
        System.out.println(sb);
    }

    // ═════════════ 자식 JVM ═════════════
    static volatile Object sink;
    static final class Node { Node next; long v; }
    static long hwm() throws Exception { for (String l : Files.readAllLines(Path.of("/proc/self/status"))) if (l.startsWith("VmHWM")) return Long.parseLong(l.replaceAll("\\D", "")) / 1024; return -1; }
    static long used() { System.gc(); long s = 0; for (var p : ManagementFactory.getMemoryPoolMXBeans()) if (p.getType() == MemoryType.HEAP) s += p.getUsage().getUsed(); return s; }
    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "press" -> {                                   // 약 100 MiB를 쥐고 일부를 계속 교체 + 짧게 사는 쓰레기
                int n = Integer.parseInt(a[2]); Object[] keep = new Object[n]; Object[] ring = new Object[4096];
                long end = System.currentTimeMillis() + Long.parseLong(a[1]); int i = 0;
                while (System.currentTimeMillis() < end) { for (int k = 0; k < 100; k++) keep[(i * 7919 + k) % n] = new byte[1000]; for (int k = 0; k < 2000; k++) ring[(i + k) & 4095] = new byte[64]; i++; }
                sink = keep; System.out.println(i + "회");
            }
            case "size" -> {
                long b0 = used(); Object[] arr = new Object[10_000_000]; long b1 = used();
                Object[] nodes = new Object[4_000_000]; long b2 = used(); for (int i = 0; i < nodes.length; i++) nodes[i] = new Node(); long b3 = used();
                sink = new Object[] { arr, nodes };
                System.out.printf("Object[1,000만] %.1f MiB · 객체 하나당 %.1f 바이트 · UseCompressedOops=%s%n", (b1 - b0) / 1048576.0, (b3 - b2) / 4_000_000.0,
                        ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class).getVMOption("UseCompressedOops").getValue());
            }
            case "alloc" -> {
                long t0 = System.nanoTime(); long total = 0;
                try { for (int i = 0; i < 2048 * 16; i++) { sink = new byte[64 * 1024]; total += 64 * 1024; } System.out.printf("2 GiB 할당 %.0f ms%n", (System.nanoTime() - t0) / 1e6); }
                catch (OutOfMemoryError e) { System.out.printf("%,d MiB 할당 뒤 OutOfMemoryError: %s%n", total >> 20, e.getMessage()); }
            }
            case "service" -> {                                  // 살아 있는 약 300 MiB(Node 1,200만 개를 배열에) + 매 반복 일부 교체 + 요청 쓰레기
                Node[] live = new Node[12_000_000]; for (int i = 0; i < live.length; i++) live[i] = new Node();
                var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
                long c0 = os.getProcessCpuTime(), end = System.currentTimeMillis() + 6000, req = 0; Object[] ring = new Object[8192]; int seed = 7;
                while (System.currentTimeMillis() < end) {
                    for (int k = 0; k < 1000; k++) { StringBuilder sb = new StringBuilder(); sb.append("req-").append(req).append(k); ring[(int) (req * 1000 + k) & 8191] = sb.toString(); }
                    for (int k = 0; k < 50; k++) { seed = seed * 1103515245 + 12345; live[(seed >>> 1) % live.length] = new Node(); }
                    req++;
                }
                sink = live;
                System.out.printf("%.1f %.2f %d%n", req * 1000 / 1e6, (os.getProcessCpuTime() - c0) / 1e9, hwm());
            }
            case "idle" -> System.out.println(hwm());
        }
    }
}
