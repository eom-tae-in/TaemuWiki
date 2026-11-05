import java.lang.management.*;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import javax.management.*;

/**
 * 16-04 세대별 GC — 수명 분포, 한 객체의 일생(나이·주소·공간), 세대 크기, 조기 승격, 큰 객체, 세대를 나눈 효과.
 *   javac -d out GenDemo.java && java -Dstdout.encoding=UTF-8 -cp out GenDemo
 * 각 실험은 GC 옵션을 바꾼 새 JVM에서 돌아요.
 */
public class GenDemo {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }

    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up") && !l.startsWith("WARNING")).toList();
        p.waitFor();
        return out;
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        gens(); life(); one(); sizes(); premature(); big(); benefit();
    }

    // ───────────── ⓪ JDK 25의 GC는 모두 세대를 나누나 ─────────────
    static void gens() throws Exception {
        System.out.println("⓪ GC별 수집기 이름과 힙 영역 (GarbageCollectorMXBean · MemoryPoolMXBean)");
        String[][] gcs = { { "Serial", "-XX:+UseSerialGC" }, { "Parallel", "-XX:+UseParallelGC" }, { "G1", "-XX:+UseG1GC" }, { "ZGC", "-XX:+UseZGC" },
                { "Shenandoah", "-XX:+UseShenandoahGC" }, { "Shenandoah 세대", "-XX:+UseShenandoahGC", "-XX:ShenandoahGCMode=generational" } };
        for (String[] g : gcs) {
            List<String> args = new ArrayList<>(Arrays.asList(g).subList(1, g.length)); args.addAll(List.of("-Xmx300m", "GenDemo", "names"));
            System.out.printf("   %-14s %s%n", g[0], String.join(" | ", run(args.toArray(String[]::new))));
        }
    }

    // ───────────── ① 수명 분포 — 대부분 젊어서 죽는다 ─────────────
    static void life() throws Exception {
        System.out.println("① 요청 처리 흉내(임시 객체 + 최근 세션 + 사전) — Serial, 젊은 세대 64 MiB(Eden 51.2 MiB)");
        Path log = Files.createTempFile("age", ".log");
        run("-XX:+UseSerialGC", "-Xmx256m", "-Xmn64m", "-Xlog:gc+age=trace,gc=info:file=" + log, "GenDemo", "work", "400000");
        Pattern ageP = Pattern.compile("GC\\((\\d+)\\) - age +(\\d+): +(\\d+) bytes"), young = Pattern.compile("GC\\((\\d+)\\) Pause Young");
        Map<Integer, long[]> ages = new TreeMap<>(); int youngs = 0;
        for (String l : Files.readAllLines(log)) {
            Matcher m = ageP.matcher(l); if (m.find()) ages.computeIfAbsent(Integer.parseInt(m.group(1)), k -> new long[16])[Integer.parseInt(m.group(2))] = Long.parseLong(m.group(3));
            if (young.matcher(l).find()) youngs++;
        }
        double eden = 51.2 * 1024 * 1024; long sum1 = 0; int n = 0;
        for (long[] t : ages.values()) { sum1 += t[1]; n++; }
        System.out.printf("   젊은 GC %d번 · Eden(51.2 MiB)을 채운 객체 중 첫 GC를 살아남은 것 평균 %.0f KiB = %.2f%% → %.2f%%는 첫 GC 전에 죽음%n",
                youngs, sum1 / (double) n / 1024, sum1 / (double) n / eden * 100, 100 - sum1 / (double) n / eden * 100);
        long[] last = ages.values().stream().reduce((x, y) -> y).orElseThrow();
        StringBuilder sb = new StringBuilder("   마지막 GC의 나이별 생존(KiB): ");
        for (int i = 1; i < 16; i++) if (last[i] > 0) sb.append(i).append("살 ").append(last[i] / 1024).append(" · ");
        System.out.println(sb);
    }

    // ───────────── ② 한 객체의 일생 ─────────────
    static void one() throws Exception {
        System.out.println("② 객체 하나를 쥐고 젊은 GC를 일으키며 나이(마크 워드 3~6비트)와 주소를 관찰 — Serial, -Xmn16m");
        for (String l : run("-XX:+UseSerialGC", "-Xmx64m", "-Xmn16m", "GenDemo", "one")) System.out.println("   " + l);
    }

    // ───────────── ③ 세대 크기 ─────────────
    static void sizes() throws Exception {
        System.out.println("③ 세대 크기 기본값 — NewRatio=2(젊은:늙은 = 1:2), SurvivorRatio=8(Eden:Survivor 하나 = 8:1), -Xmx300m 최대 크기");
        for (String l : run("-XX:+UseSerialGC", "-Xmx300m", "GenDemo", "pools")) System.out.println("   Serial   " + l);
        for (String l : run("-XX:+UseSerialGC", "-Xmx300m", "-XX:NewRatio=1", "-XX:SurvivorRatio=4", "GenDemo", "pools")) System.out.println("   NewRatio=1 SurvivorRatio=4   " + l);
    }

    // ───────────── ④ 조기 승격 ─────────────
    static void premature() throws Exception {
        System.out.println("④ 조기 승격 — 중간 수명(약 3 MiB의 최근 세션)이 Survivor에 안 들어가면 (Serial, -Xmx128m -Xmn24m, 요청 40만 건)");
        String[][] cases = { { "SurvivorRatio=8 (Survivor 2.4 MiB)", "-XX:SurvivorRatio=8" }, { "SurvivorRatio=2 (Survivor 6 MiB)", "-XX:SurvivorRatio=2" } };
        for (String[] c : cases) {
            Path log = Files.createTempFile("pre", ".log");
            run("-XX:+UseSerialGC", "-Xmx128m", "-Xmn24m", c[1], "-Xlog:gc+age=debug,gc=info,gc+heap=debug:file=" + log, "GenDemo", "work", "400000", "nodict");
            int y = 0, f = 0; double yms = 0, fms = 0; List<Integer> th = new ArrayList<>(); long promoted = 0, lastDelta = 0;
            Pattern p = Pattern.compile("Pause (Young|Full).* ([0-9.]+)ms"), t = Pattern.compile("new threshold (\\d+)"), ten = Pattern.compile("Tenured: (\\d+)K\\(\\d+K\\)->(\\d+)K");
            for (String l : Files.readAllLines(log)) {
                Matcher mm = ten.matcher(l); if (mm.find()) lastDelta = Long.parseLong(mm.group(2)) - Long.parseLong(mm.group(1));
                Matcher m = p.matcher(l); if (m.find()) { if (m.group(1).equals("Young")) { y++; yms += Double.parseDouble(m.group(2)); promoted += Math.max(lastDelta, 0); } else { f++; fms += Double.parseDouble(m.group(2)); } }
                Matcher mt = t.matcher(l); if (mt.find()) th.add(Integer.parseInt(mt.group(1)));
            }
            Collections.sort(th);
            System.out.printf("   %-34s 젊은 GC %3d번(%.0f ms) · 늙은 세대로 승격 %.0f MiB · 전체 GC %d번(%.0f ms) · 승격 문턱 가운데값 %d%n", c[0], y, yms, promoted / 1024.0, f, fms, th.isEmpty() ? -1 : th.get(th.size() / 2));
        }
    }

    // ───────────── ⑤ 큰 객체 ─────────────
    static void big() throws Exception {
        System.out.println("⑤ 큰 배열은 어디에 생기나 (풀 사용량 변화)");
        for (String l : run("-XX:+UseSerialGC", "-Xmx128m", "-Xmn16m", "GenDemo", "big", "4", "14")) System.out.println("   Serial(Eden 12.8 MiB) " + l);
        for (String l : run("-XX:+UseG1GC", "-Xmx128m", "-XX:G1HeapRegionSize=1m", "GenDemo", "big", "0.4", "0.6")) System.out.println("   G1(리전 1 MiB)        " + l);
    }

    // ───────────── ⑥ 세대를 나눈 효과 ─────────────
    static void benefit() throws Exception {
        System.out.println("⑥ 세대를 나누면 — 끝까지 사는 노드 600만 개(약 140 MiB) + 짧게 사는 쓰레기 약 4.5 GiB(long[8] 6,000만 개), -Xms1g -Xmx1g, 3번 중 가운데");
        String j21 = System.getProperty("jdk21");                                              // -Djdk21=<JDK 21 경로>를 주면 21의 ZGC 두 모드도 비교
        List<String[]> cases = new ArrayList<>(List.of(new String[] { "25 Shenandoah(세대 없음)", "", "-XX:+UseShenandoahGC" }, new String[] { "25 Shenandoah(세대)", "", "-XX:+UseShenandoahGC", "-XX:ShenandoahGCMode=generational" }));
        if (j21 != null) { cases.add(new String[] { "21 ZGC(세대 없음)", j21, "-XX:+UseZGC" }); cases.add(new String[] { "21 ZGC(세대)", j21, "-XX:+UseZGC", "-XX:+ZGenerational" }); }
        for (String[] c : cases) {
            List<String> res = new ArrayList<>();
            for (int r = 0; r < 3; r++) {
                List<String> cmd = new ArrayList<>(List.of(c[1].isEmpty() ? java() : Path.of(c[1], "bin", "java").toString(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "-Xms1g", "-Xmx1g"));
                cmd.addAll(Arrays.asList(c).subList(2, c.length)); cmd.addAll(List.of("GenDemo", "bench"));
                Process pr = new ProcessBuilder(cmd).redirectErrorStream(true).start();
                res.add(new String(pr.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> l.matches("^[0-9].*")).findFirst().orElse("0 실패")); pr.waitFor();
            }
            res.sort(Comparator.comparingDouble(s -> Double.parseDouble(s.split(" ")[0])));
            System.out.printf("   %-24s %s%n", c[0], res.get(1).substring(res.get(1).indexOf(' ') + 1));
        }
    }

    // ═════════════ 자식 JVM 쪽 ═════════════
    static volatile Object sink;
    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "names" -> {
                List<String> gc = new ArrayList<>(); for (var b : ManagementFactory.getGarbageCollectorMXBeans()) gc.add(b.getName());
                List<String> pools = new ArrayList<>(); for (var p : ManagementFactory.getMemoryPoolMXBeans()) if (p.getType() == MemoryType.HEAP) pools.add(p.getName());
                System.out.println("수집기 " + gc + " | 영역 " + pools);
            }
            case "pools" -> {
                StringBuilder sb = new StringBuilder();
                for (var p : ManagementFactory.getMemoryPoolMXBeans()) if (p.getType() == MemoryType.HEAP) sb.append(p.getName()).append(" ").append(p.getUsage().getMax() / 1024 / 1024.0).append(" MiB · ");
                System.out.println(sb);
            }
            case "work" -> work(Integer.parseInt(a[1]), a.length < 3);
            case "one" -> one(a);
            case "big" -> big(a);
            case "bench" -> bench();
        }
    }

    // 요청 하나 = 임시 객체 약 10 KiB + 최근 세션 링(3,000칸 × 1 KiB, 약 3 MiB) + (선택) 시작할 때 만든 사전 약 20 MiB
    static void work(int requests, boolean dict) {
        List<int[]> dictionary = new ArrayList<>(); if (dict) for (int i = 0; i < 20_000; i++) dictionary.add(new int[254]);
        byte[][] sessions = new byte[3_000][]; long s = 0;
        for (int r = 0; r < requests; r++) {
            StringBuilder sb = new StringBuilder();
            for (int k = 0; k < 40; k++) sb.append("field").append(k).append('=').append(r * k).append(';');   // 임시 문자열들
            Map<String, String> m = new HashMap<>(); for (String kv : sb.toString().split(";")) { int e = kv.indexOf('='); m.put(kv.substring(0, e), kv.substring(e + 1)); }
            s += m.size();
            sessions[r % sessions.length] = new byte[1000];                                                     // 3,000건 뒤에 덮어써지는 세션
        }
        sink = dictionary; if (s == 42) System.out.println();
    }

    // ── ② ──
    static sun.misc.Unsafe U;
    static long age(Object o) { return (U.getLong(o, 0L) >>> 3) & 0xF; }
    static long addr(Object[] holder) { return U.getInt(holder, (long) U.arrayBaseOffset(Object[].class)) & 0xFFFFFFFFL; }
    static String where(long addr) throws Exception {
        String info = (String) ManagementFactory.getPlatformMBeanServer().invoke(new ObjectName("com.sun.management:type=DiagnosticCommand"), "gcHeapInfo",
                new Object[] { null }, new String[] { String[].class.getName() });
        Matcher m = Pattern.compile("(eden|from|to  |the ) space.*?\\[0x([0-9a-f]+), 0x[0-9a-f]+, 0x([0-9a-f]+)\\)").matcher(info);
        while (m.find()) { long lo = Long.parseLong(m.group(2), 16), hi = Long.parseLong(m.group(3), 16);
            if (addr >= lo && addr < hi) return switch (m.group(1)) { case "eden" -> "Eden"; case "from" -> "Survivor(from)"; case "to  " -> "Survivor(to)"; default -> "Old(Tenured)"; }; }
        return "?";
    }
    static void one(String[] a) throws Exception {
        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true); U = (sun.misc.Unsafe) f.get(null);
        var young = ManagementFactory.getGarbageCollectorMXBeans().get(0);
        where(0); where(0); System.gc();                     // JMX 초기화로 생긴 객체들을 미리 늙은 세대로 보내 둠(Survivor를 비워 두려고)
        Object[] holder = { new int[4] };
        System.out.printf("만든 직후: 나이 %d · 주소 0x%x · %s%n", age(holder[0]), addr(holder), where(addr(holder)));
        long prevAddr = addr(holder);
        for (int gc = 1; gc <= 18; gc++) {
            long c = young.getCollectionCount();
            while (young.getCollectionCount() == c) sink = new byte[256];                                    // Eden을 채워 젊은 GC 한 번
            long ad = addr(holder);
            System.out.printf("젊은 GC %2d번 뒤: 나이 %2d · 주소 0x%x · %-15s%s%n", gc, age(holder[0]), ad, where(ad), ad == prevAddr ? " (안 움직임)" : "");
            prevAddr = ad;
        }
    }

    // ── ⑤ ──
    static void big(String[] a) {
        Map<String, Long> before = usage();
        Object[] keep = new Object[a.length - 1];
        for (int i = 1; i < a.length; i++) {
            int bytes = (int) (Double.parseDouble(a[i]) * 1024 * 1024);
            Map<String, Long> b0 = usage();
            keep[i - 1] = new byte[bytes];
            Map<String, Long> b1 = usage();
            StringBuilder sb = new StringBuilder(String.format("byte[%s MiB] → ", a[i]));
            for (String k : b1.keySet()) { long d = b1.get(k) - b0.get(k); if (Math.abs(d) >= 64 * 1024) sb.append(k).append(String.format(" %+.1f MiB  ", d / 1048576.0)); }
            System.out.println(sb.toString().endsWith("→ ") ? sb + "풀 사용량 변화 없음 — 지금 쓰던 Eden 리전 안" : sb);
        }
        sink = keep; before.size();
    }
    static Map<String, Long> usage() { Map<String, Long> m = new LinkedHashMap<>(); for (var p : ManagementFactory.getMemoryPoolMXBeans()) if (p.getType() == MemoryType.HEAP) m.put(p.getName(), p.getUsage().getUsed()); return m; }

    // ── ⑥ ──
    static void bench() {
        var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        Node head = null; for (int i = 0; i < 6_000_000; i++) { Node n = new Node(); n.next = head; n.v = i; head = n; }   // 노드 600만 개(약 140 MiB), 끝까지 삶
        long t0 = System.nanoTime(), c0 = os.getProcessCpuTime(); long s = 0;
        Map<String, Long> cyc0 = cycles();
        long[][] ring = new long[1024][];                                                                     // 쓰레기가 탈출 분석으로 사라지지 않게, 1,024번 뒤 버려지는 고리에 담음
        for (int r = 0; r < 60_000_000; r++) { long[] g = new long[8]; g[r & 7] = r; ring[r & 1023] = g; s += ring[(r + 1) & 1023] == null ? 0 : 1; }
        long t1 = System.nanoTime(), c1 = os.getProcessCpuTime(); Map<String, Long> cyc1 = cycles();
        StringBuilder sb = new StringBuilder();
        for (String k : cyc1.keySet()) sb.append(k).append(' ').append(cyc1.get(k) - cyc0.getOrDefault(k, 0L)).append("번 ");
        System.out.printf("%.3f 걸린 시간 %.2f s · 프로세스 CPU %.2f s · %s%n", (c1 - c0) / 1e9, (t1 - t0) / 1e9, (c1 - c0) / 1e9, sb);
        sink = head; if (s == 42) System.out.println();
    }
    static final class Node { Node next; long v; }
    static Map<String, Long> cycles() { Map<String, Long> m = new LinkedHashMap<>(); for (var b : ManagementFactory.getGarbageCollectorMXBeans()) if (b.getName().contains("Cycles")) m.put(b.getName(), b.getCollectionCount()); return m; }
}
