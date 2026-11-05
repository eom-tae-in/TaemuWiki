import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * 16-15 GC 로그 읽기 — 통합 로깅(-Xlog)의 문법(태그·수준·출력·꾸밈·옵션), 한 줄 해부, G1 GC 종류,
 * 상세 수준별 분량, 파일 회전, 실행 중에 켜기(jcmd VM.log), 옛 플래그, 다른 GC의 로그, 안전점 로그,
 * 그리고 로그만으로 정지 시간 분포·GC 시간 비율·할당 속도·살아 있는 양을 계산하는 작은 분석기.
 *   javac -d out LogDemo.java && java -Dstdout.encoding=UTF-8 -cp out LogDemo
 */
public class LogDemo {
    static final Path DIR = Path.of(System.getProperty("java.io.tmpdir"), "logdemo");
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static String jcmd() { return Path.of(System.getProperty("java.home"), "bin", "jcmd").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static List<String> exec(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static void title(String s) { System.out.println(s); }
    static void line(String s) { System.out.println("   " + s); }
    static volatile Object sink;

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        Files.createDirectories(DIR);
        basic(); oneGc(); kinds(); verbosity(); decorators(); rotation(); legacy(); runtime(); others(); safepoint(); analyze();
    }

    // ---------- 작업 부하 ----------
    /** young: 금방 죽는 객체 위주 · mixed: 한동안 살다 죽는 객체가 Old를 채웠다 비움 */
    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "young" -> work(1_500, 64, 2_000);
            case "mixed" -> work(4_000, 8, 60_000);
            case "wait" -> { Thread.sleep(800); work(1_500, 64, 2_000); }
            case "measured" -> measured();
            default -> throw new IllegalArgumentException(a[0]);
        }
    }
    static void work(long ms, int keepEvery, int ring) {
        Object[] keep = new Object[ring];
        long end = System.nanoTime() + ms * 1_000_000;
        int i = 0;
        while (System.nanoTime() < end) {
            sink = new byte[1024];
            if ((i++ % keepEvery) == 0) keep[(i / keepEvery) % ring] = new byte[1024];
        }
    }
    static void measured() {
        com.sun.management.ThreadMXBean t = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long b0 = t.getCurrentThreadAllocatedBytes(), s = System.nanoTime();
        work(3_000, 8, 60_000);
        long b1 = t.getCurrentThreadAllocatedBytes();
        System.out.printf("MEASURED alloc=%d bytes in %.3f s%n", b1 - b0, (System.nanoTime() - s) / 1e9);
    }

    // ---------- ① 기본 한 줄 ----------
    static void basic() throws Exception {
        title("① -Xlog:gc (G1, -Xmx256m) — 처음 다섯 줄");
        run("-Xmx256m", "-Xlog:gc", "LogDemo", "young").stream().limit(5).forEach(LogDemo::line);
    }

    // ---------- ② GC 하나를 -Xlog:gc* 로 ----------
    static void oneGc() throws Exception {
        title("② -Xlog:gc* — GC 하나(GC(3))에 대해 찍히는 모든 줄");
        run("-Xmx256m", "-Xlog:gc*", "LogDemo", "young").stream().filter(l -> l.contains("GC(3)")).forEach(LogDemo::line);
    }

    // ---------- ③ G1의 GC 종류 ----------
    static void kinds() throws Exception {
        title("③ 한동안 살다 죽는 객체가 많은 부하(-Xmx128m)에서 나온 G1 로그 줄의 종류와 횟수");
        List<String> out = run("-Xmx128m", "-Xlog:gc", "LogDemo", "mixed");
        Pattern p = Pattern.compile("GC\\(\\d+\\) (.+?)(?: \\d+M->\\d+M\\(\\d+M\\))? [\\d.]+ms$");
        Map<String, Integer> count = new LinkedHashMap<>();
        for (String l : out) { Matcher m = p.matcher(l.replaceAll("^\\[[^]]*\\]\\[[^]]*\\]\\[[^]]*\\] ", "")); if (m.find()) count.merge(m.group(1), 1, Integer::sum); }
        count.forEach((k, v) -> line(String.format("%4d번  %s", v, k)));
        out.stream().filter(l -> l.contains("Pause Remark") || l.contains("Pause Cleanup") || l.contains("Mixed")).limit(3).forEach(l -> line("예: " + l));
    }

    // ---------- ④ 상세 수준과 분량 ----------
    static void verbosity() throws Exception {
        title("④ 같은 부하, 로그 설정별 줄 수·바이트 (GC 한 번당)");
        for (String sel : List.of("gc", "gc*", "gc*=debug", "gc*=trace")) {
            Path f = DIR.resolve("v.log");
            Files.deleteIfExists(f);
            run("-Xmx256m", "-Xlog:" + sel + ":file=" + f + "::filecount=0", "LogDemo", "young");
            List<String> lines = Files.readAllLines(f);
            long gcs = lines.stream().filter(l -> l.matches(".*\\[gc\\s*\\] GC\\(\\d+\\) Pause.*")).count();
            if (gcs == 0) gcs = lines.stream().map(l -> { Matcher m = Pattern.compile("GC\\((\\d+)\\)").matcher(l); return m.find() ? m.group(1) : null; }).filter(Objects::nonNull).distinct().count();
            line(String.format("%-11s GC %3d번 · %,7d줄 · %,10d바이트 · GC당 %,6.0f줄 %,8.0f바이트", sel, gcs, lines.size(), Files.size(f), lines.size() / (double) gcs, Files.size(f) / (double) gcs));
            Files.delete(f);
        }
        title("   gc+age=trace 가 보여 주는 나이표(생존 공간의 나이별 바이트) 예:");
        run("-Xmx128m", "-Xlog:gc+age=trace", "LogDemo", "mixed").stream().filter(l -> l.contains("GC(5)")).limit(6).forEach(l -> line("  " + l));
    }

    // ---------- ⑤ 꾸밈(decorators) ----------
    static void decorators() throws Exception {
        title("⑤ 꾸밈(decorators) — 같은 줄 앞에 붙는 정보");
        String host = java.net.InetAddress.getLocalHost().getHostName();
        for (String d : List.of("uptime,level,tags", "time,uptime", "utctime,pid,tid", "uptimemillis,hostname", "none")) {
            String l = run("-Xmx256m", "-Xlog:gc:stdout:" + d, "LogDemo", "young").stream().filter(x -> x.contains("GC(1)")).findFirst().orElse("?");
            line(String.format("%-22s %s", d, l.replace("[" + host + "]", "[호스트명]").replaceAll("\\[\\d{3,}\\]", "[번호]")));
        }
    }

    // ---------- ⑥ 파일 회전 ----------
    static void rotation() throws Exception {
        title("⑥ 파일 회전: -Xlog:gc*=debug:file=gc.log:time,uptime:filecount=3,filesize=64k");
        Path d = Files.createTempDirectory(DIR, "rot");
        run("-Xmx128m", "-Xlog:gc*=debug:file=" + d.resolve("gc.log") + ":time,uptime:filecount=3,filesize=64k", "LogDemo", "mixed");
        try (var s = Files.list(d)) {
            for (Path f : s.sorted().toList()) { line(String.format("%-10s %,8d바이트", f.getFileName(), Files.size(f))); Files.delete(f); }
        }
        Files.delete(d);
    }

    // ---------- ⑦ 옛 플래그 ----------
    static void legacy() throws Exception {
        title("⑦ JDK 8 시절 GC 로그 플래그를 JDK 25에 주면");
        for (String f : List.of("-XX:+PrintGCDetails", "-XX:+PrintGC", "-verbose:gc", "-Xloggc:" + DIR.resolve("old.log"), "-XX:+PrintGCTimeStamps", "-XX:+PrintGCDateStamps", "-XX:+UseGCLogFileRotation")) {
            List<String> out = run("-Xmx256m", f, "LogDemo", "young");
            String first = out.isEmpty() ? "(출력 없음)" : out.get(0);
            String label = f.startsWith("-Xloggc") ? "-Xloggc:<파일>" : f;
            line(String.format("%-28s → %s", label, first.length() > 110 ? first.substring(0, 110) + "…" : first));
        }
        Files.deleteIfExists(DIR.resolve("old.log"));
    }

    // ---------- ⑧ 실행 중에 켜기 ----------
    static void runtime() throws Exception {
        title("⑧ 로그 없이 시작한 JVM에 jcmd VM.log 로 GC 로그 켜기");
        Path f = DIR.resolve("live.log");
        Files.deleteIfExists(f);
        List<String> cmd = new ArrayList<>(List.of(java(), "-Xmx256m", "-cp", System.getProperty("java.class.path"), "LogDemo", "wait"));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        Thread.sleep(300);
        List<String> r = exec(jcmd(), String.valueOf(p.pid()), "VM.log", "output=" + f, "what=gc", "decorators=uptime");
        line("jcmd 응답: " + r.stream().filter(l -> !l.startsWith(String.valueOf(p.pid()))).collect(Collectors.joining(" ")).trim());
        List<String> list = exec(jcmd(), String.valueOf(p.pid()), "VM.log", "list");
        list.stream().filter(l -> l.contains("live.log") || l.startsWith(" #")).forEach(l -> line("VM.log list: " + l.trim()));
        p.getInputStream().readAllBytes();
        p.waitFor();
        List<String> lines = Files.readAllLines(f);
        line("live.log 줄 수 " + lines.size() + " · 첫 줄: " + (lines.isEmpty() ? "?" : lines.get(0)));
        Files.delete(f);
    }

    // ---------- ⑨ 다른 GC의 로그 ----------
    static void others() throws Exception {
        title("⑨ 같은 부하, 다른 GC의 -Xlog:gc 한 사이클");
        for (String gc : List.of("-XX:+UseSerialGC", "-XX:+UseParallelGC", "-XX:+UseZGC", "-XX:+UseShenandoahGC")) {
            List<String> out = run("-Xmx256m", gc, "-Xlog:gc", "LogDemo", "young");
            line(gc.substring(8) + ":");
            out.stream().filter(l -> l.contains("GC(1)")).limit(4).forEach(l -> line("  " + l));
        }
    }

    // ---------- ⑩ 안전점 로그 ----------
    static void safepoint() throws Exception {
        title("⑩ -Xlog:gc,safepoint — GC 한 번의 정지 시간 vs 안전점 전체");
        List<String> out = run("-Xmx256m", "-Xlog:gc,safepoint", "LogDemo", "young");
        int idx = -1;
        for (int i = 0; i < out.size(); i++) if (out.get(i).contains("GC(2) Pause")) idx = i;
        for (int i = Math.max(0, idx); i < Math.min(out.size(), idx + 2); i++) line(out.get(i));
    }

    // ---------- ⑪ 로그 분석기 ----------
    record Pause(double t, String kind, long before, long after, long total, double ms) {}
    static final Pattern PAUSE = Pattern.compile("\\[(\\d+\\.\\d+)s\\].*GC\\(\\d+\\) (Pause .*?) (\\d+)M->(\\d+)M\\((\\d+)M\\) (\\d+\\.\\d+)ms");

    static void analyze() throws Exception {
        title("⑪ 로그만으로 계산하기 (-Xmx128m, 3초 부하, -Xlog:gc:file)");
        Path f = DIR.resolve("an.log");
        Files.deleteIfExists(f);
        List<String> out = run("-Xmx128m", "-Xlog:gc:file=" + f + ":uptime", "LogDemo", "measured");
        List<Pause> ps = new ArrayList<>();
        for (String l : Files.readAllLines(f)) {
            Matcher m = PAUSE.matcher(l);
            if (m.find()) ps.add(new Pause(Double.parseDouble(m.group(1)), m.group(2).trim(), Long.parseLong(m.group(3)), Long.parseLong(m.group(4)), Long.parseLong(m.group(5)), Double.parseDouble(m.group(6))));
        }
        Files.delete(f);
        double[] ms = ps.stream().mapToDouble(Pause::ms).sorted().toArray();
        double sum = Arrays.stream(ms).sum();
        double span = ps.get(ps.size() - 1).t() - ps.get(0).t();
        long allocMiB = 0;
        for (int i = 1; i < ps.size(); i++) allocMiB += Math.max(0, ps.get(i).before() - ps.get(i - 1).after());
        double floorAvg = ps.stream().filter(p -> p.kind().startsWith("Pause Young")).mapToLong(Pause::after).average().orElse(0);
        line(String.format("정지 %d번 · 합 %.1f ms · 평균 %.2f · 중앙값 %.2f · p99 %.2f · 최대 %.2f ms", ms.length, sum, sum / ms.length, ms[ms.length / 2], ms[(int) Math.ceil(ms.length * 0.99) - 1], ms[ms.length - 1]));
        line(String.format("첫 GC~마지막 GC %.2f초 · 그사이 정지 비율(GC 시간 비율) %.1f%%", span, sum / 1000 / span * 100));
        line(String.format("로그로 추정한 할당: (각 GC 전 - 직전 GC 후)의 합 = %,d MiB → %,.0f MiB/s", allocMiB, allocMiB / span));
        String meas = out.stream().filter(l -> l.startsWith("MEASURED")).findFirst().orElse("?");
        Matcher mm = Pattern.compile("alloc=(\\d+) bytes in ([\\d.]+) s").matcher(meas);
        if (mm.find()) line(String.format("실제 할당(ThreadMXBean): %,d MiB / %s초 → %,.0f MiB/s", Long.parseLong(mm.group(1)) >> 20, mm.group(2), (Long.parseLong(mm.group(1)) >> 20) / Double.parseDouble(mm.group(2))));
        line(String.format("영 GC 직후 사용량 평균 %.1f MiB (살아 있는 양의 근사 · 실제 유지 데이터는 1 KiB × 6만 칸 ≈ 59 MiB)", floorAvg));
        Map<String, Long> byKind = ps.stream().collect(Collectors.groupingBy(Pause::kind, TreeMap::new, Collectors.counting()));
        byKind.forEach((k, v) -> line(String.format("   %4d번  %s", v, k)));
    }
}
