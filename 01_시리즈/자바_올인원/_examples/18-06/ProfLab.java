import java.io.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;
import jdk.jfr.*;
import jdk.jfr.consumer.*;

/**
 * 18-06 프로파일러와 플레임 그래프 — ① 세이프포인트 치우침(직접 만든 getStackTrace 표본기 vs JFR vs JFR+DebugNonSafepoints),
 * ② '가게' 일을 JFR로 표본 떠서 접힌 스택(collapsed stack)과 플레임 그래프 SVG 만들기(CPU / 벽시계 / 할당),
 * ③ getAllStackTraces 표본기의 비용.
 *   javac -d out ProfLab.java && java -Dstdout.encoding=UTF-8 -cp out ProfLab [그림을 쓸 폴더]
 */
public class ProfLab {
    static final Path BIN = Path.of(System.getProperty("java.home"), "bin");
    static volatile long sink;
    static volatile long end;

    // ---------------- ① 치우침 실험용 일 ----------------
    static long leaf(long x) {                                       // 비싼 곱셈·나눗셈 네 줄 — 인라인되면 안에 세이프포인트 확인이 없음
        long y = x * 6364136223846793005L / 3 + 1442695040888963407L;
        y = y * 6364136223846793005L / 5 + 1442695040888963407L;
        y = y * 6364136223846793005L / 7 + 1442695040888963407L;
        return y * 6364136223846793005L / 11 + 1442695040888963407L;
    }
    static long cheap(long x) { return x ^ (x >>> 7); }
    static void spin() {
        long a = 0;
        for (int i = 0; i < 2_000_000_000; i++) {
            a += leaf(i);
            a += cheap(a);
            if ((i & 0xFFFFF) == 0 && System.nanoTime() > end) break;
        }
        sink = a;
    }
    static void bias(Path out) throws Exception {
        end = System.nanoTime() + 5_000_000_000L;
        Recording r = new Recording();
        r.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(10));
        r.start();
        Thread w = Thread.ofPlatform().name("w").start(() -> { while (System.nanoTime() < end) spin(); });
        Map<String, Integer> gst = new TreeMap<>();
        Thread.sleep(1500);
        while (w.isAlive()) {
            StackTraceElement[] st = w.getStackTrace();                       // 다른 스레드의 스택 = 그 스레드가 세이프포인트에 올 때까지 기다림
            if (st.length > 0) gst.merge(st[0].getMethodName() + ":" + st[0].getLineNumber(), 1, Integer::sum);
            Thread.sleep(5);
        }
        r.stop(); r.dump(out);
        Map<String, Integer> jfr = new TreeMap<>();
        for (RecordedEvent e : RecordingFile.readAllEvents(out)) {
            if (!e.getEventType().getName().equals("jdk.ExecutionSample") || !e.getThread("sampledThread").getJavaName().equals("w")) continue;
            RecordedFrame f = e.getStackTrace().getFrames().get(0);
            jfr.merge(f.getMethod().getName() + ":" + f.getLineNumber(), 1, Integer::sum);
        }
        System.out.println("getStackTrace " + gst);
        System.out.println("JFR " + jfr);
    }

    // ---------------- ② '가게' 일 ----------------
    static final Object AUDIT = new Object();
    static long parse(int i) {
        String req = "id=" + i + ";qty=" + (i % 9 + 1) + ";price=" + (i % 1000) + ";coupon=" + (i % 7 == 0 ? "Y" : "N");
        long s = 0;
        for (String kv : req.split(";")) { String v = kv.substring(kv.indexOf('=') + 1); if (Character.isDigit(v.charAt(0))) s += Integer.parseInt(v); }
        return s;
    }
    static double tax(double amount, int k) { double t = amount; for (int j = 0; j < 40; j++) t = t * 1.0001 + Math.sqrt(t + j); return t - amount + k; }
    static double price(int i) { double total = 0; for (int k = 0; k < 8; k++) total += tax(i % 1000 + k, k); return total; }
    static String render(int i, double p) { return String.format("주문 %d: %.2f원 (%s)", i, p, i % 2 == 0 ? "카드" : "현금"); }
    static void queryDb(int i) { if (i % 1000 == 0) sleep(1); }                     // 1,000번에 한 번 1 ms "DB"
    static void audit(int i) { if (i % 2000 == 0) synchronized (AUDIT) { sleep(1); } } // 2,000번에 한 번 락 잡고 1 ms 감사 기록
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }
    static void handle(int i) {
        long q = parse(i);
        double p = price(i);
        queryDb(i);
        String s = render(i, p + q);
        audit(i);
        sink += s.length();
    }

    static void shop(int seconds, int wallMs, Path dir) throws Exception {
        end = System.nanoTime() + seconds * 1_000_000_000L;
        AtomicLong reqs = new AtomicLong();
        List<Thread> ws = new ArrayList<>();
        for (int k = 0; k < 2; k++) ws.add(Thread.ofPlatform().name("worker-" + k).start(() -> { int i = 0; while (System.nanoTime() < end) { handle(i++); reqs.incrementAndGet(); } }));
        Map<String, Long> wall = new HashMap<>();
        long samples = 0;
        if (wallMs > 0) {                                                       // 직접 만든 벽시계 표본기: 상태와 상관없이 모든 일꾼의 스택
            while (ws.get(0).isAlive()) {
                for (var e : Thread.getAllStackTraces().entrySet()) {
                    if (!e.getKey().getName().startsWith("worker-")) continue;
                    StackTraceElement[] st = e.getValue();
                    if (st.length == 0) continue;
                    StringBuilder sb = new StringBuilder(e.getKey().getState().toString());
                    for (int d = st.length - 1; d >= 0; d--) sb.append(';').append(frame(st[d].getClassName(), st[d].getMethodName()));
                    wall.merge(sb.toString(), 1L, Long::sum);
                }
                samples++;
                Thread.sleep(wallMs);
            }
        }
        for (Thread w : ws) w.join();
        if (dir != null && wallMs > 0) write(dir.resolve("wall.collapsed"), wall);
        System.out.println("REQS " + reqs.get() + " SAMPLES " + samples);
    }
    static String frame(String cls, String m) {
        int lam = cls.indexOf("$$Lambda");
        String c = lam >= 0 ? cls.substring(0, lam) + "$$Lambda" : cls.replaceAll("[./]0x[0-9a-f]+$", "");   // 숨은 클래스 번호 지우기
        c = c.substring(c.lastIndexOf('.') + 1);
        return c + "." + m;
    }
    static void write(Path p, Map<String, Long> m) throws IOException {
        Files.write(p, m.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e -> e.getKey() + " " + e.getValue()).toList());
    }
    static Map<String, Long> read(Path p) throws IOException {
        Map<String, Long> m = new LinkedHashMap<>();
        for (String l : Files.readAllLines(p)) { int s = l.lastIndexOf(' '); m.merge(l.substring(0, s), Long.parseLong(l.substring(s + 1)), Long::sum); }
        return m;
    }

    // ---------------- 접힌 스택 → 플레임 그래프 SVG ----------------
    static final class Node { final String name; long value; final TreeMap<String, Node> kids = new TreeMap<>(); Node(String n) { name = n; } }
    static String flame(Map<String, Long> stacks, String title, String unit) {
        Node root = new Node("all");
        int maxDepth = 0;
        for (var e : stacks.entrySet()) {
            Node n = root;
            n.value += e.getValue();
            String[] fs = e.getKey().split(";");
            maxDepth = Math.max(maxDepth, fs.length);
            for (String f : fs) { n = n.kids.computeIfAbsent(f, Node::new); n.value += e.getValue(); }
        }
        int W = 1200, FH = 17, top = 46, H = top + (maxDepth + 1) * FH + 30;
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 %d %d\" width=\"%d\" height=\"%d\" font-family=\"Menlo, Consolas, 'D2Coding', monospace\" font-size=\"11\">%n", W, H, W, H));
        sb.append(String.format("<rect x=\"0\" y=\"0\" width=\"%d\" height=\"%d\" fill=\"#fdfaf3\"/>%n", W, H));
        sb.append(String.format("<text x=\"%d\" y=\"24\" text-anchor=\"middle\" font-size=\"16\" fill=\"#222\">%s</text>%n", W / 2, esc(title)));
        sb.append(String.format("<text x=\"%d\" y=\"40\" text-anchor=\"middle\" font-size=\"11\" fill=\"#555\">%s</text>%n", W / 2,
                esc("가로 폭 = 그 함수가 스택에 있던 표본 비율(시간 순서 아님) · 세로 = 호출 깊이(아래가 바깥) · 전체 " + String.format("%,d", root.value) + unit)));
        draw(sb, root, 10, W - 20, H - 30, FH, root.value, 0);
        sb.append("</svg>\n");
        return sb.toString();
    }
    static void draw(StringBuilder sb, Node n, double x, double w, int yBottom, int fh, long total, int depth) {
        double y = yBottom - (depth + 1) * fh;
        String fill = color(n.name, depth);
        String pct = String.format("%.1f%%", n.value * 100.0 / total);
        sb.append(String.format(Locale.ROOT, "<g><title>%s — %,d (%s)</title><rect x=\"%.2f\" y=\"%.2f\" width=\"%.2f\" height=\"%d\" fill=\"%s\" stroke=\"#fdfaf3\" stroke-width=\"0.6\" rx=\"1.5\"/>",
                esc(n.name), n.value, pct, x, y, Math.max(w, 0.3), fh - 1, fill));
        int chars = (int) ((w - 6) / 6.7);
        if (chars >= 3) {
            String label = n.name.length() > chars ? n.name.substring(0, Math.max(1, chars - 1)) + "…" : n.name;
            sb.append(String.format(Locale.ROOT, "<text x=\"%.2f\" y=\"%.2f\" fill=\"#1a1a1a\">%s</text>", x + 3, y + fh - 5, esc(label)));
        }
        sb.append("</g>\n");
        double cx = x;
        for (Node k : n.kids.values()) {
            double kw = w * k.value / n.value;
            draw(sb, k, cx, kw, yBottom, fh, total, depth + 1);
            cx += kw;
        }
    }
    static String color(String name, int depth) {
        if (depth == 0) return "#d9d2c3";
        if (name.equals("RUNNABLE") || name.equals("BLOCKED") || name.equals("WAITING") || name.equals("TIMED_WAITING"))
            return switch (name) { case "RUNNABLE" -> "#e8b04a"; case "BLOCKED" -> "#d9534f"; case "WAITING" -> "#7aa6d6"; default -> "#9ec3e6"; };
        boolean app = name.startsWith("ProfLab");
        boolean wait = name.contains("sleep") || name.contains("park") || name.contains("wait");
        int h = Math.abs(name.hashCode());
        if (wait) return String.format("#%02x%02x%02x", 140 + h % 30, 180 + h % 30, 225);
        if (app) return String.format("#%02x%02x%02x", 235, 120 + h % 50, 60 + h % 30);       // 우리 코드: 주황
        return String.format("#%02x%02x%02x", 235, 190 + h % 40, 80 + h % 40);                 // JDK 코드: 노랑
    }
    static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }

    // ---------------- 관찰하는 쪽 ----------------
    static List<String> run(String... args) throws Exception {
        List<String> c = new ArrayList<>(List.of(BIN.resolve("java").toString()));
        c.addAll(List.of(args));
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up") && !l.contains("[jfr")).toList();
        p.waitFor();
        return out;
    }
    static String pctMap(String line) {
        String body = line.substring(line.indexOf('{') + 1, line.length() - 1);
        Map<String, Integer> m = new LinkedHashMap<>();
        for (String kv : body.split(", ")) m.put(kv.split("=")[0], Integer.parseInt(kv.split("=")[1]));
        int tot = m.values().stream().mapToInt(Integer::intValue).sum();
        int leafN = m.entrySet().stream().filter(e -> e.getKey().startsWith("leaf")).mapToInt(Map.Entry::getValue).sum();
        return String.format("표본 %d개 · leaf 줄 %d%% · %s", tot, leafN * 100 / tot, m.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(6).map(e -> e.getKey() + "=" + e.getValue()).toList());
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("bias")) { bias(Path.of(a[1])); return; }
        if (a.length > 0 && a[0].equals("shop")) { shop(Integer.parseInt(a[1]), Integer.parseInt(a[2]), a.length > 3 ? Path.of(a[3]) : null); return; }
        Path svgDir = a.length > 0 ? Path.of(a[0]) : Path.of(".");
        Path tmp = Files.createTempDirectory("proflab");
        String cp = System.getProperty("java.class.path");

        System.out.println("① 세이프포인트 치우침 — 진짜 일은 leaf()의 곱셈·나눗셈(23~26줄)인데, 표본은 어디를 가리키나");
        for (String[] m : new String[][] { {}, { "-XX:+UnlockDiagnosticVMOptions", "-XX:+DebugNonSafepoints" } }) {
            List<String> args = new ArrayList<>(List.of(m));
            args.addAll(List.of("-cp", cp, "ProfLab", "bias", tmp.resolve("b.jfr").toString()));
            List<String> out = run(args.toArray(String[]::new));
            String flag = m.length == 0 ? "" : " + DebugNonSafepoints";
            out.stream().filter(l -> l.startsWith("getStackTrace")).forEach(l -> System.out.printf("   %-34s %s%n", "Thread.getStackTrace 표본기" + flag, pctMap(l)));
            out.stream().filter(l -> l.startsWith("JFR")).forEach(l -> System.out.printf("   %-34s %s%n", "JFR ExecutionSample" + flag, pctMap(l)));
        }

        System.out.println("\n② '가게' 일 6초 — 일꾼 2명: parse → price(tax) → queryDb(1,000번에 1번 1 ms 잠) → render(String.format) → audit(2,000번에 1번 락 잡고 1 ms)");
        Path rec = tmp.resolve("shop.jfr");
        List<String> out = run("-XX:+UnlockDiagnosticVMOptions", "-XX:+DebugNonSafepoints",
                "-XX:StartFlightRecording:filename=" + rec + ",settings=profile", "-cp", cp, "ProfLab", "shop", "6", "0");
        System.out.println("   JFR 실행(CPU·할당): " + out.stream().filter(l -> l.startsWith("REQS")).findFirst().orElse(String.join(" | ", out)));
        out = run("-cp", cp, "ProfLab", "shop", "6", "10", tmp.toString());
        System.out.println("   벽시계 표본기 실행(따로): " + out.stream().filter(l -> l.startsWith("REQS")).findFirst().orElse(String.join(" | ", out)));
        Map<String, Long> cpu = new HashMap<>(), alloc = new HashMap<>();
        Map<String, Long> self = new HashMap<>();
        long cpuN = 0;
        for (RecordedEvent e : RecordingFile.readAllEvents(rec)) {
            String n = e.getEventType().getName();
            boolean ex = n.equals("jdk.ExecutionSample"), al = n.equals("jdk.ObjectAllocationSample");
            if (!ex && !al) continue;
            RecordedThread t = ex ? e.getThread("sampledThread") : e.getThread("eventThread");
            if (t == null || t.getJavaName() == null || !t.getJavaName().startsWith("worker-") || e.getStackTrace() == null) continue;
            List<RecordedFrame> fs = e.getStackTrace().getFrames();
            StringBuilder sb = new StringBuilder();
            for (int d = fs.size() - 1; d >= 0; d--) { if (sb.length() > 0) sb.append(';'); sb.append(frame(fs.get(d).getMethod().getType().getName(), fs.get(d).getMethod().getName())); }
            if (ex) {
                cpu.merge(sb.toString(), 1L, Long::sum); cpuN++;
                self.merge(frame(fs.get(0).getMethod().getType().getName(), fs.get(0).getMethod().getName()), 1L, Long::sum);
            } else alloc.merge(sb.toString() + ";" + e.getClass("objectClass").getName().replaceAll(".*\\.", ""), e.getLong("weight"), Long::sum);
        }
        write(tmp.resolve("cpu.collapsed"), cpu);
        System.out.printf("   CPU 표본(jdk.ExecutionSample) %,d개 → 접힌 스택 %,d줄. 처음 몇 줄:%n", cpuN, cpu.size());
        Files.readAllLines(tmp.resolve("cpu.collapsed")).stream().sorted(Comparator.comparingLong((String l) -> -Long.parseLong(l.substring(l.lastIndexOf(' ') + 1)))).limit(4)
                .forEach(l -> System.out.println("     " + (l.length() > 150 ? "…" + l.substring(l.length() - 149) : l)));
        final long cpuTotal = cpuN;
        System.out.println("   맨 위(self) 상위: " + self.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(8).map(e -> e.getKey() + " " + e.getValue() * 100 / cpuTotal + "%").toList());
        System.out.println("   handle 아래(total) 몫: " + total(cpu, List.of("ProfLab.parse", "ProfLab.price", "ProfLab.render", "ProfLab.queryDb", "ProfLab.audit")));
        Map<String, Long> wall = read(tmp.resolve("wall.collapsed"));
        long wallN = wall.values().stream().mapToLong(Long::longValue).sum();
        System.out.printf("   벽시계 표본(직접 만든 getAllStackTraces, 10 ms) %,d개 · 상태별 %s%n", wallN,
                wall.entrySet().stream().collect(Collectors.groupingBy(e -> e.getKey().substring(0, e.getKey().indexOf(';')), TreeMap::new, Collectors.summingLong(Map.Entry::getValue))));
        System.out.println("   handle 아래(total) 몫: " + total(wall, List.of("ProfLab.parse", "ProfLab.price", "ProfLab.render", "ProfLab.queryDb", "ProfLab.audit")));
        long allocTotal = alloc.values().stream().mapToLong(Long::longValue).sum();
        System.out.printf("   할당 표본(jdk.ObjectAllocationSample, 무게=바이트) 합 %,d MB · handle 아래 몫 %s%n", allocTotal >> 20, total(alloc, List.of("ProfLab.parse", "ProfLab.price", "ProfLab.render")));
        Files.createDirectories(svgDir);
        Files.writeString(svgDir.resolve("18-06_flame_cpu.svg"), flame(cpu, "CPU 플레임 그래프 — JFR 실행 표본, 일꾼 2명, 6초", "개 표본"));
        Files.writeString(svgDir.resolve("18-06_flame_wall.svg"), flame(wall, "벽시계 플레임 그래프 — 상태와 상관없이 10 ms마다 (맨 아래 칸 = 스레드 상태)", "개 표본"));
        Files.writeString(svgDir.resolve("18-06_flame_alloc.svg"), flame(alloc, "할당 플레임 그래프 — JFR 할당 표본(맨 위 칸 = 할당한 클래스)", " B"));
        System.out.println("   → " + svgDir.resolve("18-06_flame_cpu.svg") + ", …_wall.svg, …_alloc.svg");

        System.out.println("\n③ 표본기의 비용 — Thread.getAllStackTraces()를 간격마다(= 매번 전체 세이프포인트), 4초 처리 요청 수 (두 바퀴)");
        for (int round = 0; round < 2; round++)
            for (int ms : new int[] { 0, 10, 1 }) {
                String r = run("-cp", cp, "ProfLab", "shop", "4", String.valueOf(ms)).stream().filter(l -> l.startsWith("REQS")).findFirst().orElse("?");
                System.out.printf("   %-14s %s%n", ms == 0 ? "표본기 없음" : ms + " ms 간격", r);
            }
        try (Stream<Path> s = Files.list(tmp)) { for (Path p : s.toList()) Files.delete(p); }
        Files.delete(tmp);
    }
    static String total(Map<String, Long> stacks, List<String> names) {
        long all = stacks.values().stream().mapToLong(Long::longValue).sum();
        Map<String, Long> m = new LinkedHashMap<>();
        for (String n : names) m.put(n.replace("ProfLab.", ""), stacks.entrySet().stream().filter(e -> Arrays.asList(e.getKey().split(";")).contains(n)).mapToLong(Map.Entry::getValue).sum() * 100 / Math.max(1, all));
        return m.toString().replace("=", " ").replace(",", "%,").replace("}", "%}");
    }
}
