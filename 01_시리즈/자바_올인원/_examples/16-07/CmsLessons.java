import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * 16-07 CMS — 지금 JDK에서의 CMS 옵션, 옮기지 않는 늙은 세대의 단편화(장난감), 동시 GC가 늦으면(계산),
 * 오늘의 G1이 같은 상황에서 하는 일(실측).
 *   javac -d out CmsLessons.java && java -Dstdout.encoding=UTF-8 -cp out CmsLessons
 */
public class CmsLessons {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String javaBin, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(javaBin)); cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        option(); fragmentation(); race(); g1Today();
    }

    // ① 지금 JDK에서 CMS를 켜면
    static void option() throws Exception {
        System.out.println("① -XX:+UseConcMarkSweepGC 를 주면");
        String j21 = System.getProperty("jdk21");
        System.out.println("   JDK " + Runtime.version().feature() + ": " + String.join(" / ", run(java(), "-XX:+UseConcMarkSweepGC", "-version").subList(0, 2)));
        if (j21 != null) System.out.println("   JDK 21: " + String.join(" / ", run(Path.of(j21, "bin", "java").toString(), "-XX:+UseConcMarkSweepGC", "-version").subList(0, 2)));
    }

    // ② 옮기지 않는 늙은 세대: 빈 칸 목록 + 합치기 vs 압축
    static long seed;
    static int rnd(int n) { seed ^= seed << 13; seed ^= seed >>> 7; seed ^= seed << 17; return (int) Long.remainderUnsigned(seed, n); }
    static void fragmentation() {
        System.out.println("② 늙은 세대 장난감(2만 칸) — 매 주기 작은 객체 60개(1~8칸)와 3주기마다 큰 배열(80~239칸)을 승격받고, 살아 있는 것의 1.7%가 죽음(가득 차면 약 95%에서 균형)");
        for (boolean compact : new boolean[] { false, true }) {
            seed = 0x2545F4914F6CDD1DL;
            int cap = 20_000;
            TreeMap<Integer, Integer> live = new TreeMap<>();          // 시작 칸 → 크기
            int top = 0;                                                 // 압축 방식의 다음 할당 위치
            String result = null;
            for (int cycle = 1; cycle <= 3000 && result == null; cycle++) {
                // 승격: 작은 객체 60개 + 가끔 큰 배열 하나
                List<Integer> sizes = new ArrayList<>();
                for (int i = 0; i < 60; i++) sizes.add(1 + rnd(8));
                if (cycle % 3 == 0) sizes.add(80 + rnd(160));
                for (int sz : sizes) {
                    int at = compact ? (top + sz <= cap ? top : -1) : firstFit(live, cap, sz);
                    if (at < 0) {
                        int used = live.values().stream().mapToInt(Integer::intValue).sum();
                        result = String.format("주기 %d에서 %d칸 승격 실패 · 사용 %.1f%% · 빈 칸 합계 %,d칸 · 가장 큰 구멍 %,d칸 · 구멍 %,d개", cycle, sz, used * 100.0 / cap, cap - used,
                                compact ? cap - top : largest(live, cap), compact ? 1 : holes(live, cap));
                        break;
                    }
                    live.put(at, sz); if (compact) top = at + sz;
                }
                // 죽음: 살아 있는 것 중 일부가 죽음(작은 것 40%, 큰 것 30%)
                live.entrySet().removeIf(e -> rnd(1000) < 17);
                if (compact) { TreeMap<Integer, Integer> moved = new TreeMap<>(); int d = 0; for (var e : live.entrySet()) { moved.put(d, e.getValue()); d += e.getValue(); } live = moved; top = d; }
            }
            System.out.println((compact ? "   압축(G1·Parallel식) : " : "   쓸기만(CMS식)       : ") + (result == null ? "3,000주기 동안 실패 없음" : result));
        }
    }
    static int firstFit(TreeMap<Integer, Integer> live, int cap, int sz) {
        int prevEnd = 0;
        for (var e : live.entrySet()) { if (e.getKey() - prevEnd >= sz) return prevEnd; prevEnd = e.getKey() + e.getValue(); }
        return cap - prevEnd >= sz ? prevEnd : -1;
    }
    static int largest(TreeMap<Integer, Integer> live, int cap) { int prevEnd = 0, best = 0; for (var e : live.entrySet()) { best = Math.max(best, e.getKey() - prevEnd); prevEnd = e.getKey() + e.getValue(); } return Math.max(best, cap - prevEnd); }
    static int holes(TreeMap<Integer, Integer> live, int cap) { int prevEnd = 0, n = 0; for (var e : live.entrySet()) { if (e.getKey() > prevEnd) n++; prevEnd = e.getKey() + e.getValue(); } return n + (cap > prevEnd ? 1 : 0); }

    // ③ 동시 GC가 늦으면 — 계산
    static void race() {
        System.out.println("③ 늙은 세대 4 GiB · 살아 있는 2 GiB · 동시 표시 속도 0.66 GiB/s(16-05 실측 근사) · 쓸기 2 GiB/s 가정 — 동시 주기가 끝나기 전에 꽉 차나?");
        double cap = 4096, liveMb = 2048, mark = 0.66 * 1024, sweep = 2048;
        for (double start : new double[] { 0.92, 0.70 }) {
            StringBuilder sb = new StringBuilder(String.format("   시작 문턱 %2.0f%%:", start * 100));
            for (int rate : new int[] { 50, 100, 200, 400 }) {
                double t = liveMb / mark + cap * start / sweep;            // 표시 + 쓸기 시간(초)
                double end = cap * start + rate * t;
                sb.append(String.format("  승격 %3d MB/s → 주기 %.1f s, 끝날 때 %5.1f%%%s", rate, t, end / cap * 100, end > cap ? " ✗실패" : ""));
            }
            System.out.println(sb);
        }
    }

    // ④ 오늘의 G1은 같은 상황에서
    static void g1Today() throws Exception {
        System.out.println("④ G1이 따라잡지 못할 때 — 늙은 세대로 계속 승격되는 중간 수명 객체, 힙 256 MiB (-Xlog:gc)");
        for (String[] c : new String[][] { { "G1 기본", "-XX:+UseG1GC" }, { "G1 + 전체 GC 스레드 1개", "-XX:+UseG1GC", "-XX:ParallelGCThreads=1" } }) {
            Path log = Files.createTempFile("g1", ".log");
            List<String> args = new ArrayList<>(Arrays.asList(c).subList(1, c.length));
            args.addAll(List.of("-Xmx256m", "-Xlog:gc*=info:file=" + log, "-cp", System.getProperty("java.class.path"), "CmsLessons", "press"));
            run(java(), args.toArray(String[]::new));
            int cycles = 0, full = 0, exhausted = 0; List<Double> fullMs = new ArrayList<>();
            for (String l : Files.readAllLines(log)) {
                if (l.contains("Concurrent Mark Cycle") && l.matches(".*ms$")) cycles++;
                Matcher m = Pattern.compile("Pause Full.* ([0-9.]+)ms").matcher(l); if (m.find()) { full++; fullMs.add(Double.parseDouble(m.group(1))); }
                if (l.contains("To-space exhausted") || l.contains("Evacuation Failure")) exhausted++;
            }
            Collections.sort(fullMs);
            System.out.printf("   %-24s 동시 주기 %d번 · 대피 실패 %d번 · 전체 GC %d번(가운데 %.1f ms)%n", c[0], cycles, exhausted, full, fullMs.isEmpty() ? 0 : fullMs.get(fullMs.size() / 2));
        }
    }

    static volatile Object sink;
    static void child(String[] a) {
        if (a[0].equals("press")) {                                     // 약 200 MiB를 계속 살려 두며, 그중 일부를 새 객체로 교체(늙은 세대에서 죽고 새로 승격)
            Object[] keep = new Object[200_000]; long end = System.currentTimeMillis() + 4000; int i = 0; Object[] ring = new Object[4096];
            while (System.currentTimeMillis() < end) {
                for (int k = 0; k < 200; k++) keep[(i * 7919 + k) % keep.length] = new byte[1000];
                for (int k = 0; k < 2000; k++) ring[(i + k) & 4095] = new byte[64];
                i++;
            }
            sink = keep;
        }
    }
}
