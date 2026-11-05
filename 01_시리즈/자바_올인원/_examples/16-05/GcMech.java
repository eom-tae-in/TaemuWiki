import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * 16-05 GC 핵심 메커니즘 — 세이프포인트와 STW, 세이프포인트에 늦게 오는 스레드, 쓰기 장벽 비용, 카드 테이블과 젊은 GC,
 * 삼색 마킹(장난감)과 동시 표시의 함정, G1·ZGC의 동시 표시와 멈춤.
 *   javac -d out GcMech.java && java -Dstdout.encoding=UTF-8 -cp out GcMech
 */
public class GcMech {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up") && !l.startsWith("OpenJDK 64-Bit Server VM warning")).toList();
        p.waitFor();
        return out;
    }
    static double median(List<Double> v) { if (v.isEmpty()) return -1; List<Double> s = new ArrayList<>(v); Collections.sort(s); return s.get(s.size() / 2); }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        safepoints(); ttsp(); barrier(); cards(); tricolor(); concurrent();
    }

    // ───────────── ① 세이프포인트와 STW ─────────────
    static void safepoints() throws Exception {
        System.out.println("① GC 멈춤 = 세이프포인트 — G1, 쓰레기 만들기 2초 (-Xlog:safepoint)");
        Path log = Files.createTempFile("sp", ".log");
        run("-XX:+UseG1GC", "-Xmx256m", "-Xlog:safepoint=info:file=" + log, "GcMech", "churn", "2000");
        Pattern p = Pattern.compile("Safepoint \"(\\w+)\".*Reaching safepoint: (\\d+) ns.*At safepoint: (\\d+) ns.*Total: (\\d+) ns");
        Map<String, List<double[]>> by = new TreeMap<>();
        for (String l : Files.readAllLines(log)) { Matcher m = p.matcher(l); if (m.find()) by.computeIfAbsent(m.group(1), k -> new ArrayList<>()).add(new double[] { Long.parseLong(m.group(2)) / 1e3, Long.parseLong(m.group(3)) / 1e3 }); }
        for (var e : by.entrySet()) {
            List<Double> r = new ArrayList<>(), at = new ArrayList<>(); for (double[] d : e.getValue()) { r.add(d[0]); at.add(d[1]); }
            System.out.printf("   %-28s %4d번 · 모이는 데(가운데) %6.1f µs · 멈춘 채 일한 시간(가운데) %8.1f µs%n", e.getKey(), e.getValue().size(), median(r), median(at));
        }
    }

    // ───────────── ② 세이프포인트에 늦게 오는 스레드 ─────────────
    static void ttsp() throws Exception {
        System.out.println("② 긴 int 반복문을 도는 스레드가 있을 때 System.gc() 한 번의 시간 (3번 중 가운데)");
        String[][] cases = { { "Serial (반복문 안 점검 없음: 기본)", "-XX:+UseSerialGC" }, { "Serial + UseCountedLoopSafepoints", "-XX:+UseSerialGC", "-XX:+UseCountedLoopSafepoints", "-XX:LoopStripMiningIter=1000" },
                { "G1 (기본: 1,000바퀴마다 점검)", "-XX:+UseG1GC" } };
        for (String[] c : cases) {
            List<Double> gc = new ArrayList<>(), reach = new ArrayList<>();
            for (int r = 0; r < 3; r++) {
                Path log = Files.createTempFile("tt", ".log");
                List<String> args = new ArrayList<>(Arrays.asList(c).subList(1, c.length)); args.addAll(List.of("-Xmx256m", "-Xlog:safepoint=info:file=" + log, "GcMech", "loop"));
                List<String> out = run(args.toArray(String[]::new));
                gc.add(Double.parseDouble(out.get(0)));
                Matcher m = Pattern.compile("Safepoint \"(SerialGCCollect|G1CollectFull)\".*Reaching safepoint: (\\d+) ns").matcher(Files.readString(log));
                if (m.find()) reach.add(Long.parseLong(m.group(2)) / 1e6);
            }
            System.out.printf("   %-36s System.gc() %7.1f ms · 그중 스레드가 모이길 기다린 시간 %7.1f ms%n", c[0], median(gc), median(reach));
        }
    }

    // ───────────── ③ 쓰기 장벽 비용 ─────────────
    static void barrier() throws Exception {
        System.out.println("③ 참조 대입 한 번의 비용 — 캐시에 들어가는 늙은 배열(4,096칸)에 늙은 객체를 대입 (3번 중 가운데, ns)");
        String[][] gcs = { { "Epsilon(장벽 없음)", "far", "-XX:+UnlockExperimentalVMOptions", "-XX:+UseEpsilonGC" }, { "Serial", "far", "-XX:+UseSerialGC" }, { "Parallel", "far", "-XX:+UseParallelGC" },
                { "G1 (같은 리전끼리)", "near", "-XX:+UseG1GC" }, { "G1 (다른 리전으로)", "far", "-XX:+UseG1GC" }, { "ZGC", "far", "-XX:+UseZGC" }, { "Shenandoah", "far", "-XX:+UseShenandoahGC" } };
        for (String[] g : gcs) {
            List<Double> ref = new ArrayList<>(), prim = new ArrayList<>();
            for (int r = 0; r < 3; r++) {
                List<String> args = new ArrayList<>(Arrays.asList(g).subList(2, g.length)); args.addAll(List.of("-Xmx512m", "GcMech", "store", g[1]));
                String[] o = run(args.toArray(String[]::new)).get(0).split(" ");
                ref.add(Double.parseDouble(o[0])); prim.add(Double.parseDouble(o[1]));
            }
            System.out.printf("   %-18s 참조 대입 %5.2f ns · int 대입 %5.2f ns%n", g[0], median(ref), median(prim));
        }
    }

    // ───────────── ④ 카드 테이블과 젊은 GC ─────────────
    static void cards() throws Exception {
        System.out.println("④ 늙은 배열(참조 400만 칸 = 16 MiB = 카드 32,768장)에 대입하는 위치에 따른 젊은 GC 시간 — Serial (가운데)");
        String[][] cases = { { "한 칸에만 대입(카드 1장 더러움)", "one" }, { "곳곳에 대입(카드 거의 전부 더러움)", "spread" } };
        for (String[] c : cases) {
            Path log = Files.createTempFile("ct", ".log");
            run("-XX:+UseSerialGC", "-Xmx256m", "-Xmn32m", "-Xlog:gc:file=" + log, "GcMech", "cards", c[1]);
            List<Double> ys = new ArrayList<>();
            for (String l : Files.readAllLines(log)) { Matcher m = Pattern.compile("Pause Young.* ([0-9.]+)ms").matcher(l); if (m.find()) ys.add(Double.parseDouble(m.group(1))); }
            System.out.printf("   %-34s 젊은 GC %3d번 · 가운데 %6.2f ms%n", c[0], ys.size(), median(ys));
        }
    }

    // ───────────── ⑤ 삼색 마킹 (장난감) ─────────────
    // 흰색 = 아직 못 봄, 회색 = 봤지만 자식은 아직, 검은색 = 자식까지 다 봄. 표시가 '조금씩' 진행되는 동안 프로그램이 참조를 바꾸면?
    static Map<String, List<String>> g;
    static Set<String> black, grey;
    static Deque<String> work;
    static boolean satb;
    static void step() { String o = work.poll(); if (o == null) return; for (String c : g.get(o)) shade(c); grey.remove(o); black.add(o); }
    static void shade(String o) { if (o != null && !black.contains(o) && grey.add(o)) work.add(o); }
    static void write(String obj, int field, String val) {                              // 프로그램의 참조 대입 = 여기에 쓰기 장벽이 붙음
        String old = g.get(obj).get(field);
        if (satb && old != null) shade(old);                                             // SATB: 덮어쓰기 전의 값을 회색으로
        g.get(obj).set(field, val);
    }
    static String tri(boolean useSatb) {
        satb = useSatb;
        g = new LinkedHashMap<>();
        g.put("root", new ArrayList<>(List.of("A"))); g.put("A", new ArrayList<>(Arrays.asList("B", (String) null))); g.put("B", new ArrayList<>(List.of("C"))); g.put("C", new ArrayList<>());
        black = new LinkedHashSet<>(); grey = new LinkedHashSet<>(); work = new ArrayDeque<>();
        shade("root");
        step(); step();                         // root, A까지 검은색. B는 회색, C는 흰색
        write("A", 1, g.get("B").get(0));       // 프로그램: A.f2 = B.f   (검은 A가 흰 C를 가리킴)
        write("B", 0, null);                    // 프로그램: B.f = null   (회색 B에서 C로 가는 길이 끊김)
        while (!work.isEmpty()) step();
        List<String> white = new ArrayList<>(); for (String o : g.keySet()) if (!black.contains(o)) white.add(o);
        boolean reachable = g.get("A").contains("C");
        return "표시 끝 흰색(=치울 대상) " + white + " · 그런데 C는 A에서 닿음? " + reachable + (white.contains("C") && reachable ? " → 살아 있는 C를 치움! (사라진 객체)" : " → 안전");
    }
    static void tricolor() {
        System.out.println("⑤ 삼색 마킹 장난감 — root→A→B→C, A·root를 다 본 순간 프로그램이 A.f2 = B.f; B.f = null 실행");
        System.out.println("   장벽 없음 : " + tri(false));
        System.out.println("   SATB 장벽: " + tri(true));
    }

    // ───────────── ⑥ 동시 표시 ─────────────
    static void concurrent() throws Exception {
        System.out.println("⑥ 살아 있는 노드 400만 개(약 90 MiB)를 쥐고 쓰레기를 만들 때 — 동시 표시는 길고, 멈춤은 짧다");
        Path log = Files.createTempFile("g1", ".log");
        run("-XX:+UseG1GC", "-Xmx512m", "-XX:InitiatingHeapOccupancyPercent=20", "-Xlog:gc=info,gc+marking=info:file=" + log, "GcMech", "live");
        List<Double> mark = new ArrayList<>(), remark = new ArrayList<>(), cleanup = new ArrayList<>(), start = new ArrayList<>(), young = new ArrayList<>();
        for (String l : Files.readAllLines(log)) {
            Matcher m;
            if ((m = Pattern.compile("GC\\(\\d+\\) Concurrent Mark ([0-9.]+)ms").matcher(l)).find()) mark.add(Double.parseDouble(m.group(1)));
            else if ((m = Pattern.compile("Pause Remark .* ([0-9.]+)ms").matcher(l)).find()) remark.add(Double.parseDouble(m.group(1)));
            else if ((m = Pattern.compile("Pause Cleanup .* ([0-9.]+)ms").matcher(l)).find()) cleanup.add(Double.parseDouble(m.group(1)));
            else if ((m = Pattern.compile("Pause Young \\(Concurrent Start\\).* ([0-9.]+)ms").matcher(l)).find()) start.add(Double.parseDouble(m.group(1)));
            else if ((m = Pattern.compile("Pause Young \\((Normal|Prepare Mixed|Mixed)\\).* ([0-9.]+)ms").matcher(l)).find()) young.add(Double.parseDouble(m.group(2)));
        }
        System.out.printf("   G1  동시 표시 %d번 · 가장 긴 것 %.1f ms (프로그램과 함께) | 멈춤(가운데): 표시 시작(젊은 GC에 얹음) %.1f · Remark %.2f · Cleanup %.2f ms · 보통 젊은 GC %.1f ms%n",
                mark.size(), mark.stream().mapToDouble(d -> d).max().orElse(-1), median(start), median(remark), median(cleanup), median(young));
        Path zlog = Files.createTempFile("z", ".log");
        run("-XX:+UseZGC", "-Xmx512m", "-Xlog:gc*=info:file=" + zlog, "GcMech", "live");
        List<Double> zp = new ArrayList<>(), zm = new ArrayList<>();
        for (String l : Files.readAllLines(zlog)) {
            Matcher m;
            if ((m = Pattern.compile("Pause Mark (Start|End).* ([0-9.]+)ms").matcher(l)).find()) zp.add(Double.parseDouble(m.group(2)));
            else if ((m = Pattern.compile("Pause Relocate Start.* ([0-9.]+)ms").matcher(l)).find()) zp.add(Double.parseDouble(m.group(1)));
            else if ((m = Pattern.compile(": Concurrent Mark ([0-9.]+)ms").matcher(l)).find()) zm.add(Double.parseDouble(m.group(1)));
        }
        Collections.sort(zp);
        System.out.printf("   ZGC 동시 표시 %d번 · 가장 긴 것 %.1f ms (프로그램과 함께) | 멈춤 %d번 · 가운데 %.3f ms · 가장 긴 것 %.3f ms%n", zm.size(), zm.stream().mapToDouble(d -> d).max().orElse(-1), zp.size(), median(zp), zp.isEmpty() ? -1 : zp.get(zp.size() - 1));
    }

    // ═════════════ 자식 JVM ═════════════
    static volatile Object sink;
    static volatile long vsum;
    static final class Node { Node next; long v; }
    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "churn" -> { long end = System.currentTimeMillis() + Long.parseLong(a[1]); Object[] ring = new Object[4096]; int i = 0; while (System.currentTimeMillis() < end) for (int k = 0; k < 10_000; k++) ring[i++ & 4095] = new byte[64]; }
            case "loop" -> {
                Thread t = new Thread(() -> vsum = spin(3_000_000_000L)); t.setDaemon(true); t.start();
                Thread.sleep(500);                                                      // 반복문이 JIT 컴파일(OSR)되어 돌고 있을 때
                long t0 = System.nanoTime(); System.gc(); long t1 = System.nanoTime();
                System.out.printf("%.1f%n", (t1 - t0) / 1e6);
            }
            case "store" -> {
                Object[] pool = new Object[256]; for (int i = 0; i < 256; i++) pool[i] = new Object();
                Object[] gap = new Object[a.length > 1 && a[1].equals("near") ? 0 : 4096]; for (int i = 0; i < gap.length; i++) gap[i] = new byte[1024];   // far: 대입할 객체와 배열 사이에 4 MiB를 끼워 다른 리전에 놓이게
                Object[] arr = new Object[4096]; int[] ia = new int[4096]; sink = gap;
                System.gc();                                                              // 배열과 객체를 늙은 세대로
                double bestR = 1e9, bestP = 1e9;
                for (int rep = 0; rep < 12; rep++) {
                    long t0 = System.nanoTime(); storeRefs(arr, pool, 100_000_000); long t1 = System.nanoTime(); storeInts(ia, 100_000_000); long t2 = System.nanoTime();
                    if (rep >= 4) { bestR = Math.min(bestR, (t1 - t0) / 1e8); bestP = Math.min(bestP, (t2 - t1) / 1e8); }
                }
                System.out.printf("%.3f %.3f%n", bestR, bestP);
            }
            case "cards" -> {
                Object[] old = new Object[4_000_000]; Object[] pool = new Object[256]; for (int i = 0; i < 256; i++) pool[i] = new Object();
                System.gc(); System.gc();
                boolean spread = a[1].equals("spread"); Object[] ring = new Object[1024]; int seed = 1;
                for (int r = 0; r < 40_000_000; r++) {
                    ring[r & 1023] = new byte[48];                                         // 젊은 GC를 부르는 쓰레기
                    if ((r & 3) == 0) { seed = seed * 1103515245 + 12345; old[spread ? (seed >>> 1) % old.length : 7] = pool[r & 255]; }   // 늙은 → 늙은 대입(카드만 더럽힘)
                }
                sink = old;
            }
            case "live" -> {
                Node head = null; for (int i = 0; i < 4_000_000; i++) { Node n = new Node(); n.next = head; head = n; }
                Object[] ring = new Object[4096]; long end = System.currentTimeMillis() + 4000; int i = 0;
                while (System.currentTimeMillis() < end) for (int k = 0; k < 10_000; k++) ring[i++ & 4095] = new byte[96];
                sink = head;
            }
        }
    }
    static long spin(long n) { long s = 0; for (int r = 0; r < n / 1_000_000_000L + 1; r++) for (int i = 0; i < 1_000_000_000; i++) { s += i ^ (s >>> 3); } return s; }
    static void storeRefs(Object[] arr, Object[] pool, int n) { int mask = arr.length - 1; for (int i = 0; i < n; i++) arr[(i * 7) & mask] = pool[i & 255]; }
    static void storeInts(int[] arr, int n) { int mask = arr.length - 1; for (int i = 0; i < n; i++) arr[(i * 7) & mask] = i; }
}
