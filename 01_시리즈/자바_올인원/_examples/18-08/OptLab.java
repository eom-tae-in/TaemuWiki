import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import com.sun.management.HotSpotDiagnosticMXBean;

/**
 * 18-08 JVM 옵션 총정리 — ① 플래그 전수 조사(PrintFlagsFinal), ② 기계 크기에 따라 바뀌는 기본값(인간공학),
 * ③ 옵션이 어디서 왔나(origin), ④ 여러 곳에 쓴 옵션의 우선순위, ⑤ 사라진·틀린 옵션을 주면, ⑥ 설정 보기 도구들.
 *   javac -d out OptLab.java && java -Dstdout.encoding=UTF-8 -cp out OptLab
 */
public class OptLab {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static final String CP = System.getProperty("java.class.path");

    record Run(int exit, List<String> out) {}
    static Run run(Map<String, String> env, String... args) throws Exception {
        List<String> c = new ArrayList<>(List.of(JAVA));
        c.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(c).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");                      // 이 실습 환경에 원래 있던 값은 지우고 시작
        pb.environment().remove("JDK_JAVA_OPTIONS");
        pb.environment().remove("_JAVA_OPTIONS");
        if (env != null) pb.environment().putAll(env);
        Process p = pb.start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().toList();
        return new Run(p.waitFor(), out);
    }
    record Flag(String type, String name, String value, String kinds, String origin) {}
    static final Pattern FL = Pattern.compile("^\\s*(\\S+)\\s+(\\S+)\\s+(?::?=)\\s*(.*?)\\s*\\{([^}]*)\\}\\s*\\{([^}]*)\\}\\s*$");
    static Map<String, Flag> flags(String... extra) throws Exception {
        List<String> a = new ArrayList<>(List.of(extra));
        a.addAll(List.of("-XX:+PrintFlagsFinal", "-version"));
        Map<String, Flag> m = new LinkedHashMap<>();
        for (String l : run(null, a.toArray(String[]::new)).out()) {
            Matcher x = FL.matcher(l);
            if (x.matches()) m.put(x.group(2), new Flag(x.group(1), x.group(2), x.group(3), x.group(4).trim(), x.group(5).trim()));
        }
        return m;
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("origin")) { origins(Arrays.copyOfRange(a, 1, a.length)); return; }

        System.out.println("① 플래그 전수 조사 — java -XX:+PrintFlagsFinal -version");
        Map<String, Flag> plain = flags();
        Map<String, Flag> all = flags("-XX:+UnlockDiagnosticVMOptions", "-XX:+UnlockExperimentalVMOptions");
        System.out.printf("   기본으로 보이는 플래그 %d개 · 잠금 풀면 %d개%n", plain.size(), all.size());
        System.out.println("   종류별: " + all.values().stream().collect(Collectors.groupingBy(f -> f.kinds().replaceAll("\\s+", " "), TreeMap::new, Collectors.counting())));
        System.out.println("   타입별: " + all.values().stream().collect(Collectors.groupingBy(Flag::type, TreeMap::new, Collectors.counting())));
        System.out.println("   출처별(아무 옵션 없이): " + plain.values().stream().collect(Collectors.groupingBy(Flag::origin, TreeMap::new, Collectors.counting())));
        System.out.println("   ergonomic(기계를 보고 JVM이 정한 값): " + plain.values().stream().filter(f -> f.origin().equals("ergonomic")).map(f -> f.name() + "=" + f.value()).toList());

        System.out.println("\n② 기계 크기에 따라 바뀌는 기본값 (-XX:MaxRAM, -XX:ActiveProcessorCount로 흉내)");
        String[] keys = { "UseSerialGC", "UseG1GC", "MaxHeapSize", "InitialHeapSize", "ParallelGCThreads", "ConcGCThreads", "CICompilerCount", "G1HeapRegionSize", "ThreadStackSize", "ReservedCodeCacheSize" };
        System.out.printf("   %-14s", "기계");
        for (String k : keys) System.out.printf(" %s", k);
        System.out.println();
        for (String[] m : new String[][] { { "1g", "1" }, { "1700m", "2" }, { "2g", "2" }, { "8g", "4" }, { "64g", "16" } }) {
            Map<String, Flag> f = flags("-XX:MaxRAM=" + m[0], "-XX:ActiveProcessorCount=" + m[1]);
            StringBuilder sb = new StringBuilder(String.format("   %-14s", m[0] + "·CPU " + m[1]));
            for (String k : keys) {
                String v = f.get(k).value();
                if (k.endsWith("HeapSize") || k.equals("G1HeapRegionSize") || k.equals("ReservedCodeCacheSize")) v = human(Long.parseLong(v));
                sb.append(" ").append(String.format("%-" + k.length() + "s", v));
            }
            System.out.println(sb);
        }

        System.out.println("\n③ 그 값은 어디서 왔나 — HotSpotDiagnosticMXBean.getVMOption(…).getOrigin()");
        Path rc = Files.createTempFile("vmopts", ".txt");
        Files.writeString(rc, "-XX:+HeapDumpOnOutOfMemoryError\n");
        Path flagsFile = Files.createTempFile("hotspotrc", "");
        Files.writeString(flagsFile, "+PrintConcurrentLocks\n");
        String[][] cases = { {}, { "-Xmx128m" }, { "-XX:MaxHeapSize=128m" }, { "-XX:VMOptionsFile=" + rc }, { "-XX:Flags=" + flagsFile } };
        for (String[] c : cases) {
            List<String> args = new ArrayList<>(List.of(c));
            args.addAll(List.of("-cp", CP, "OptLab", "origin", "MaxHeapSize", "HeapDumpOnOutOfMemoryError", "PrintConcurrentLocks", "UseG1GC", "ParallelGCThreads"));
            Run r = run(c.length == 0 ? Map.of("JAVA_TOOL_OPTIONS", "-XX:+PrintConcurrentLocks") : null, args.toArray(String[]::new));
            System.out.printf("   %-34s %s%n", c.length == 0 ? "(JAVA_TOOL_OPTIONS=-XX:+PrintConcurrentLocks)" : String.join(" ", c).replace(rc.toString(), "opts.txt").replace(flagsFile.toString(), ".hotspotrc"),
                    r.out().stream().filter(l -> l.startsWith("O ")).findFirst().orElse(String.join(" | ", r.out())).substring(2));
        }
        Files.delete(rc); Files.delete(flagsFile);

        System.out.println("\n④ 여러 곳에 쓰면 누가 이기나 — -Xmx를 네 군데에");
        Path argf = Files.createTempFile("args", ".txt");
        Files.writeString(argf, "-Xmx200m\n");
        Object[][] pre = {
                { Map.of(), new String[] { "-Xmx64m", "-Xmx128m" } },
                { Map.of("JAVA_TOOL_OPTIONS", "-Xmx256m"), new String[] { "-Xmx128m" } },
                { Map.of("JDK_JAVA_OPTIONS", "-Xmx512m"), new String[] { "-Xmx128m" } },
                { Map.of("_JAVA_OPTIONS", "-Xmx32m"), new String[] { "-Xmx128m" } },
                { Map.of("JAVA_TOOL_OPTIONS", "-Xmx256m", "JDK_JAVA_OPTIONS", "-Xmx512m", "_JAVA_OPTIONS", "-Xmx32m"), new String[] { "-Xmx128m" } },
                { Map.of(), new String[] { "-Xmx100m", "@" + argf } } };
        for (Object[] p : pre) {
            @SuppressWarnings("unchecked") Map<String, String> env = (Map<String, String>) p[0];
            List<String> args = new ArrayList<>(List.of((String[]) p[1]));
            args.addAll(List.of("-cp", CP, "OptLab", "origin", "MaxHeapSize"));
            Run r = run(env, args.toArray(String[]::new));
            String res = r.out().stream().filter(l -> l.startsWith("O ")).findFirst().orElse("?").substring(2);
            List<String> notes = r.out().stream().filter(l -> l.contains("Picked up")).map(l -> l.replace("NOTE: ", "")).toList();
            System.out.printf("   %-62s 명령줄 %-22s → %s%n", env.isEmpty() ? "" : env.toString(), String.join(" ", (String[]) p[1]).replace(argf.toString(), "args.txt"), res);
            if (!notes.isEmpty()) System.out.println("      " + notes);
        }
        Files.delete(argf);

        System.out.println("\n⑤ 사라진·틀린·잠긴 옵션을 주면");
        String[] bad = { "-XX:+UseConcMarkSweepGC", "-XX:MaxPermSize=256m", "-XX:+UseBiasedLocking", "-XX:+AggressiveOpts", "-XX:+UseParNewGC", "-XX:+PrintGCDetails",
                "-XX:+PrintGCTimeStamps", "-Xloggc:/tmp/gc.log", "-Xincgc", "-Xdebug", "-XX:+UseFooBar", "-XX:MaxHeapSize=lots", "-XX:+PrintAssembly", "-XX:+UseEpsilonGC",
                "-XX:+IgnoreUnrecognizedVMOptions -XX:+UseFooBar" };
        for (String b : bad) {
            List<String> args = new ArrayList<>(List.of(b.split(" ")));
            args.add("-version");
            Run r = run(null, args.toArray(String[]::new));
            String msg = r.out().stream().filter(l -> !l.startsWith("openjdk") && !l.startsWith("OpenJDK")).findFirst().orElse("(조용히 통과)");
            System.out.printf("   %-48s 종료 %d · %s%n", b, r.exit(), msg.length() > 110 ? msg.substring(0, 110) + "…" : msg);
        }

        System.out.println("\n⑥ 설정을 보는 도구들");
        Run s = run(null, "-XX:+PrintCommandLineFlags", "-version");
        System.out.println("   -XX:+PrintCommandLineFlags → " + s.out().get(0));
        Run v = run(null, "-XshowSettings:vm", "-version");
        v.out().stream().filter(l -> !l.startsWith("openjdk") && !l.startsWith("OpenJDK") && !l.isBlank()).limit(8).forEach(l -> System.out.println("   -XshowSettings:vm → " + l.trim()));
        Run x = run(null, "-X");
        System.out.printf("   java -X → %d줄 (-X 옵션 %d개)%n", x.out().size(), x.out().stream().filter(l -> l.matches("\\s{4}-X\\S.*")).count());
        Run h = run(null, "--help");
        System.out.printf("   java --help → 표준 옵션 %d개%n", h.out().stream().filter(l -> l.matches("\\s{4}-\\S.*")).count());
    }

    static void origins(String[] names) {
        var hs = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
        StringBuilder sb = new StringBuilder("O");
        for (String n : names) {
            var o = hs.getVMOption(n);
            String v = n.endsWith("HeapSize") ? human(Long.parseLong(o.getValue())) : o.getValue();
            sb.append(" ").append(n).append("=").append(v).append("(").append(o.getOrigin()).append(")");
        }
        System.out.println(sb);
    }
    static String human(long b) {
        if (b >= 1L << 30 && b % (1L << 30) == 0) return (b >> 30) + "G";
        if (b >= 1L << 20) return (b >> 20) + "M";
        if (b >= 1L << 10) return (b >> 10) + "K";
        return String.valueOf(b);
    }
}
