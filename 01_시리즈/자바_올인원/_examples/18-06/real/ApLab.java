import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import jdk.jfr.consumer.*;

/**
 * 18-06 ④~⑦ 진짜 async-profiler. 앞의 ProfLab(치우침 실험의 spin, '가게' 일)을 그대로 대상으로 써요.
 *   javac -d out ProfLab.java && javac -cp out -d out real/ApLab.java
 *   java -Dstdout.encoding=UTF-8 -cp out ApLab <async-profiler 폴더> [HTML을 쓸 폴더]
 */
public class ApLab {
    static Path lib, tmp;

    public static void main(String[] a) throws Exception {
        if (a[0].equals("spin")) { ProfLab.end = System.nanoTime() + 4_000_000_000L; while (System.nanoTime() < ProfLab.end) ProfLab.spin(); return; }
        if (a[0].equals("direct")) { direct(); return; }
        String os = System.getProperty("os.name").startsWith("Mac") ? "dylib" : "so";
        lib = Path.of(a[0], "lib", "libasyncProfiler." + os).toAbsolutePath();
        tmp = Files.createTempDirectory("aplab");

        System.out.println("④ 치우침 실험을 async-profiler로 — 진짜 일은 leaf의 네 줄(23~26)");
        System.out.println("   JVM과 함께 시작(-agentpath)           " + lines("start"));
        System.out.println("   이미 도는 JVM에 붙기(asprof <pid>)    " + lines("attach"));
        System.out.println("   붙기 + JVM에 -XX:+DebugNonSafepoints  " + lines("attach", "-XX:+UnlockDiagnosticVMOptions", "-XX:+DebugNonSafepoints"));

        System.out.println("\n⑤ '가게' 일을 네 가지 모드로 — handle 아래 몫");
        for (String e : List.of("cpu", "wall", "alloc", "lock")) {
            Path out = tmp.resolve(e + ".collapsed");
            run(agent(e.equals("alloc") || e.equals("lock") ? e : e + ",interval=1ms", out, "collapsed"), "ProfLab", "shop", "4", "0");
            Map<String, Long> m = ProfLab.read(out);
            System.out.printf("   %-5s %s%n", e, share(m));
            if (e.equals("cpu")) {
                long handle = sum(m, "ProfLab.handle"), all = m.values().stream().mapToLong(Long::longValue).sum();
                System.out.printf("         그래프 전체에서: 우리 요청 처리 %d%% · JIT 컴파일러 스레드 %d%% · GC 스레드 %d%% · 나머지 %d%%%n", pct(handle, all), pct(sum(m, "CompileBroker::"), all),
                        pct(sum(m, "WorkerThread::run"), all), 100 - pct(handle, all) - pct(sum(m, "CompileBroker::"), all) - pct(sum(m, "WorkerThread::run"), all));
            }
            if (e.equals("lock")) m.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(1)
                    .forEach(x -> System.out.println("         가장 많이 기다린 락 → " + x.getKey().substring(x.getKey().lastIndexOf(';') + 1).replaceAll("_\\[.\\]$", "") + " (부른 곳 " + x.getKey().replaceAll(".*;(ProfLab\\.\\w+);.*", "$1") + ")"));
        }
        System.out.println("\n⑥ cpu 그래프의 몫을 믿어도 될까 — 같은 일을 세 가지로 확인");
        for (int r = 1; r <= 3; r++) System.out.println("   그냥 " + r + "번째                " + cpuShare("m" + r));
        for (int r = 1; r <= 2; r++) System.out.println("   세 메서드 인라인 금지 " + r + "번째 " + cpuShare("n" + r, "-XX:CompileCommand=quiet", "-XX:CompileCommand=dontinline,ProfLab::parse", "-XX:CompileCommand=dontinline,ProfLab::price", "-XX:CompileCommand=dontinline,ProfLab::render"));
        System.out.println("   하나씩 따로 시간 재기      " + run(List.of(), "ApLab", "direct").getLast());
        if (a.length > 1) {
            Files.createDirectories(Path.of(a[1]));
            for (String e : List.of("cpu", "wall", "alloc")) run(agent(e, Path.of(a[1], e + ".html"), "flamegraph"), "ProfLab", "shop", "3", "0");
            System.out.println("   HTML 플레임 그래프 → " + a[1] + "/cpu.html, wall.html, alloc.html");
        }

        System.out.println("\n⑦ 표본기의 비용 — 3초 동안 처리한 요청 수(세 번씩, 가장 큰 값으로 비교)");
        String[][] cfg = {{"없음", null}, {"cpu 10 ms", "cpu,interval=10ms"}, {"cpu 1 ms", "cpu,interval=1ms"}, {"cpu 0.1 ms", "cpu,interval=100us"}, {"alloc", "alloc"}};
        long[] best = new long[cfg.length]; String[] txt = new String[cfg.length]; Arrays.fill(txt, "");
        for (int r = 0; r < 3; r++) for (int i = 0; i < cfg.length; i++) {
            Path out = tmp.resolve("c" + i);
            List<String> o = cfg[i][1] == null ? run(List.of(), "ProfLab", "shop", "3", "0") : run(agent(cfg[i][1], out, "collapsed"), "ProfLab", "shop", "3", "0");
            long n = o.stream().filter(l -> l.startsWith("REQS")).mapToLong(l -> Long.parseLong(l.split(" ")[1])).findFirst().orElseThrow();
            best[i] = Math.max(best[i], n); txt[i] += String.format("%,12d", n);
        }
        for (int i = 0; i < cfg.length; i++) System.out.printf("   %-11s %s   %s%s%n", cfg[i][0], txt[i], i == 0 ? "" : String.format("%+.1f%%", 100.0 * best[i] / best[0] - 100),
                cfg[i][1] == null || cfg[i][1].startsWith("alloc") ? "" : String.format("   표본 %,d개", ProfLab.read(tmp.resolve("c" + i)).values().stream().mapToLong(Long::longValue).sum()));
    }

    /** handle이 부른 메서드마다, 스택에 그 메서드가 있던 표본의 몫 */
    static String share(Map<String, Long> m) {
        long handle = sum(m, "ProfLab.handle");
        return Stream.of("parse", "price", "queryDb", "render", "audit").map(f -> f + " " + pct(sum(m, "ProfLab.handle;ProfLab." + f), handle) + "%").collect(Collectors.joining(" · "));
    }
    static String cpuShare(String name, String... jvm) throws Exception {
        Path out = tmp.resolve(name + ".collapsed");
        List<String> opts = new ArrayList<>(agent("cpu,interval=1ms", out, "collapsed")); opts.addAll(List.of(jvm));
        run(opts, "ProfLab", "shop", "3", "0");
        Map<String, Long> m = ProfLab.read(out);
        long handle = sum(m, "ProfLab.handle"), self = m.entrySet().stream().filter(e -> e.getKey().endsWith(";ProfLab.render")).mapToLong(Map.Entry::getValue).sum();
        return share(m) + "   (맨 위가 render " + pct(self, handle) + "%)";
    }
    /** 프로파일러 없이, 메서드마다 150만 번씩 시간 재기(마지막 네 번째 것만 씀) */
    static void direct() {
        int n = 1_500_000; double d = 0; long q = 0;
        for (int r = 0; r < 4; r++) {
            long t0 = System.nanoTime(); for (int i = 0; i < n; i++) q += ProfLab.parse(i);
            long t1 = System.nanoTime(); for (int i = 0; i < n; i++) d += ProfLab.price(i);
            long t2 = System.nanoTime(); for (int i = 0; i < n; i++) q += ProfLab.render(i, i * 1.5).length();
            long t3 = System.nanoTime();
            if (d + q == 0) System.out.println();
            System.out.printf("parse %d%% · price %d%% · render %d%%   (한 번에 %d / %d / %d ns)%n", pct(t1 - t0, t3 - t0), pct(t2 - t1, t3 - t0), pct(t3 - t2, t3 - t0), (t1 - t0) / n, (t2 - t1) / n, (t3 - t2) / n);
        }
    }

    static long pct(long x, long all) { return Math.round(100.0 * x / all); }
    static long sum(Map<String, Long> m, String part) { return m.entrySet().stream().filter(e -> e.getKey().contains(part)).mapToLong(Map.Entry::getValue).sum(); }
    static List<String> agent(String event, Path out, String format) { return List.of("-agentpath:" + lib + "=start,event=" + event + "," + format + ",file=" + out); }

    static List<String> run(List<String> jvm, String... args) throws Exception {
        List<String> c = new ArrayList<>(jvm); c.addAll(List.of("-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"))); c.addAll(List.of(args));
        return ProfLab.run(c.toArray(String[]::new));
    }

    /** spin을 표본 떠서(결과는 JFR 파일) 맨 위 프레임의 줄 번호를 세요 */
    static String lines(String how, String... jvm) throws Exception {
        Path out = tmp.resolve(how + jvm.length + ".jfr");
        if (how.equals("start")) run(List.of("-agentpath:" + lib + "=start,event=cpu,interval=5ms,jfr,file=" + out), "ApLab", "spin");
        else {
            List<String> c = new ArrayList<>(List.of(ProfLab.BIN.resolve("java").toString())); c.addAll(List.of(jvm)); c.addAll(List.of("-cp", System.getProperty("java.class.path"), "ApLab", "spin"));
            Process p = new ProcessBuilder(c).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            Thread.sleep(1200);                                                       // 이미 컴파일이 끝난 뒤에 붙기
            new ProcessBuilder(lib.getParent().getParent().resolve("bin/asprof").toString(), "-e", "cpu", "-i", "5ms", "-d", "2", "-o", "jfr", "-f", out.toString(), "" + p.pid()).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor();
            p.waitFor();
        }
        Map<String, Integer> m = new HashMap<>();
        for (RecordedEvent e : RecordingFile.readAllEvents(out)) {
            if (!e.getEventType().getName().equals("jdk.ExecutionSample") || e.getStackTrace() == null) continue;
            var fs = e.getStackTrace().getFrames();
            if (fs.stream().noneMatch(f -> f.getMethod().getName().equals("spin"))) continue;
            m.merge(fs.get(0).getMethod().getName() + ":" + fs.get(0).getLineNumber(), 1, Integer::sum);
        }
        int all = m.values().stream().mapToInt(Integer::intValue).sum(), leaf = m.entrySet().stream().filter(e -> e.getKey().startsWith("leaf")).mapToInt(Map.Entry::getValue).sum();
        return String.format("표본 %3d · leaf 줄 %2d%% · %s", all, Math.round(100.0 * leaf / Math.max(1, all)), m.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(5).map(e -> e.getKey() + " = " + e.getValue()).collect(Collectors.joining(", ")));
    }
}
