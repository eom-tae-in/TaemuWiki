import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.spi.ToolProvider;

/**
 * 17-07 시작 시간 최적화 — 같은 "작은 서비스"(app/App.java)를 CDS 끔 / 기본 CDS / AppCDS / AOT 캐시(JDK 25, Project Leyden)로
 * 띄워 시작 시간·클래스 출처·데우기 곡선·파일 크기를 재고, 캐시가 버려지는 경우를 확인해요.
 *   javac -d out Startup.java && java -Dstdout.encoding=UTF-8 -cp out Startup      (약 3분, 임시 폴더에 jar·캐시를 만들고 지움)
 */
public class Startup {
    static Path work;
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    record Run(List<String> out, double ms, int exit) {}
    static Run run(List<String> args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8"));
        cmd.addAll(args);
        long t = System.nanoTime();
        Process p = new ProcessBuilder(cmd).directory(work.toFile()).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        int code = p.waitFor();
        return new Run(out, (System.nanoTime() - t) / 1e6, code);
    }
    static List<String> L(String... a) { return new ArrayList<>(List.of(a)); }
    static List<String> with(List<String> flags, String... rest) { List<String> l = new ArrayList<>(flags); l.addAll(List.of(rest)); return l; }
    /** n번 실행한 벽시계 시간의 중앙값 */
    static double median(List<String> args, int n) throws Exception {
        double[] t = new double[n];
        for (int i = 0; i < n; i++) t[i] = run(args).ms();
        Arrays.sort(t);
        return t[n / 2];
    }
    static String line(Run r, String prefix) { return r.out().stream().filter(l -> l.startsWith(prefix)).findFirst().orElse("?"); }

    public static void main(String[] a) throws Exception {
        work = Files.createTempDirectory("startup");
        try {
            build();
            Map<String, List<String>> cfg = caches();
            hello();
            appStartup(cfg);
            warmup(cfg);
            pitfalls();
        } finally {
            try (var s = Files.walk(work)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        }
    }

    static void build() throws Exception {
        Path src = Path.of("app", "App.java").toAbsolutePath();
        Path classes = work.resolve("classes");
        int rc = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", classes.toString(), src.toString());
        if (rc != 0) throw new IllegalStateException("javac");
        ToolProvider.findFirst("jar").orElseThrow().run(System.out, System.err, "cf", work.resolve("app.jar").toString(), "-C", classes.toString(), ".");
    }

    // =============== 캐시 만들기 ===============
    static Map<String, List<String>> caches() throws Exception {
        System.out.println("⓪ 캐시 만들기 (훈련 실행 = 요청 30개를 처리하는 한 번의 실행)");
        Run app = run(L("-XX:ArchiveClassesAtExit=app.jsa", "-cp", "app.jar", "App", "30"));
        System.out.printf("   AppCDS(동적 아카이브)  -XX:ArchiveClassesAtExit=app.jsa  훈련 %.0f ms → %,d KiB%n", app.ms(), Files.size(work.resolve("app.jsa")) / 1024);
        Run aot = run(L("-XX:AOTCacheOutput=app.aot", "-cp", "app.jar", "App", "30"));
        aot.out().stream().filter(l -> l.contains("AOTCache creation is complete") || l.startsWith("Launching child")).forEach(l -> System.out.println("     " + l.replaceAll("/\\S+/bin/java", "…/bin/java")));
        System.out.printf("   AOT 캐시(JDK 25)      -XX:AOTCacheOutput=app.aot          훈련+조립 %.0f ms → %,d KiB%n", aot.ms(), Files.size(work.resolve("app.aot")) / 1024);
        Path base = Path.of(System.getProperty("java.home"), "lib", "server", "classes.jsa");
        if (Files.exists(base)) System.out.printf("   (참고) JDK에 들어 있는 기본 CDS 아카이브 lib/server/classes.jsa %,d KiB%n", Files.size(base) / 1024);
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("CDS 끔(-Xshare:off)", L("-Xshare:off"));
        m.put("기본(JDK 클래스만 CDS)", L());
        m.put("AppCDS", L("-XX:SharedArchiveFile=app.jsa"));
        m.put("AOT 캐시", L("-XX:AOTCache=app.aot"));
        return m;
    }

    // =============== ① hello world ===============
    static void hello() throws Exception {
        System.out.println("\n① hello 출력만 하고 끝나는 실행 — 벽시계 시간(ms, 11번 중앙값)");
        run(L("-XX:AOTCacheOutput=hello.aot", "-cp", "app.jar", "App", "hello"));
        String[][] cfgs = { { "-Xshare:off" }, {}, { "-XX:TieredStopAtLevel=1" }, { "-XX:+UseSerialGC" }, { "-XX:AOTCache=hello.aot" }, { "-XX:AOTCache=hello.aot", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1" } };
        String[] names = { "CDS 끔", "기본", "C1만(TieredStopAtLevel=1)", "Serial GC", "AOT 캐시", "AOT 캐시 + Serial + C1만" };
        for (int k = 0; k < cfgs.length; k++) System.out.printf("   %-28s %5.1f ms%n", names[k], median(with(L(cfgs[k]), "-cp", "app.jar", "App", "hello"), 11));
    }

    // =============== ② 작은 서비스의 시작 ===============
    static void appStartup(Map<String, List<String>> cfg) throws Exception {
        System.out.println("\n② 작은 서비스 시작(설정 XML·정규식·날짜·스트림·스레드 풀 준비) — 벽시계(7번 중앙값) · App이 잰 init · 로드한 클래스의 출처");
        for (var e : cfg.entrySet()) {
            double wall = median(with(e.getValue(), "-cp", "app.jar", "App", "0"), 7);
            Run r = run(with(e.getValue(), "-cp", "app.jar", "App", "0"));
            Run log = run(with(e.getValue(), "-Xlog:class+load", "-cp", "app.jar", "App", "0"));
            Map<String, Integer> src = new TreeMap<>();
            for (String l : log.out()) {
                Matcher m = Pattern.compile("\\[class,load\\] \\S+ source: (.*)$").matcher(l);
                if (!m.find()) continue;
                String s = m.group(1);
                String k = s.startsWith("shared objects file") ? "아카이브" : s.startsWith("jrt:") ? "JDK 모듈(jrt)" : s.contains("app.jar") ? "app.jar" : s.contains("__JVM_LookupDefineClass__") || s.contains("Lambda") || s.contains("LambdaForm") ? "실행 중 생성" : "기타";
                src.merge(k, 1, Integer::sum);
            }
            System.out.printf("   %-24s 벽시계 %5.0f ms · %s · 클래스 %,d개 %s%n", e.getKey(), wall, line(r, "INIT").replaceAll(" REQ.*", "").replace("INIT", "init") + " ms",
                    src.values().stream().mapToInt(Integer::intValue).sum(), src);
        }
    }

    // =============== ③ 데우기 곡선 ===============
    static void warmup(Map<String, List<String>> cfg) throws Exception {
        System.out.println("\n③ 데우기 곡선 — 요청(3,000줄 파싱·집계) 80개의 처리 시간(ms), 5번 실행의 요청별 중앙값");
        Map<String, List<String>> c = new LinkedHashMap<>();
        c.put("기본", cfg.get("기본(JDK 클래스만 CDS)"));
        c.put("AppCDS", cfg.get("AppCDS"));
        c.put("AOT 캐시", cfg.get("AOT 캐시"));
        c.put("AOT 캐시, 프로파일 안 씀", L("-XX:AOTCache=app.aot", "-XX:+UnlockDiagnosticVMOptions", "-XX:-AOTReplayTraining"));
        int[] show = { 1, 2, 3, 5, 10, 20, 40, 80 };
        System.out.print("   요청 번호                ");
        for (int s : show) System.out.printf("%7s", "#" + s);
        System.out.println("   1~80 합계");
        for (var e : c.entrySet()) {
            double[][] t = new double[5][];
            for (int k = 0; k < 5; k++) {
                String[] p = line(run(with(e.getValue(), "-cp", "app.jar", "App", "80")), "INIT").replaceAll(".*REQ ", "").replaceAll(" ACC.*", "").trim().split(" ");
                t[k] = Arrays.stream(p).mapToDouble(Double::parseDouble).toArray();
            }
            double[] med = new double[80];
            for (int i = 0; i < 80; i++) { double[] v = { t[0][i], t[1][i], t[2][i], t[3][i], t[4][i] }; Arrays.sort(v); med[i] = v[2]; }
            System.out.printf("   %-24s", e.getKey());
            for (int s : show) System.out.printf("%7.1f", med[s - 1]);
            System.out.printf("   %7.0f ms%n", Arrays.stream(med).sum());
        }
    }

    // =============== ④ 캐시가 버려지는 경우 ===============
    static void pitfalls() throws Exception {
        System.out.println("\n④ AOT 캐시가 쓰이지 못하는 경우 (App hello)");
        Files.copy(work.resolve("app.jar"), work.resolve("other.jar"));
        Object[][] cases = {
                { "같은 jar · 같은 설정", L("-XX:AOTCache=hello.aot", "-cp", "app.jar") },
                { "jar 이름이 다름", L("-XX:AOTCache=hello.aot", "-cp", "other.jar") },
                { "jar 이름이 다름 + AOTMode=on", L("-XX:AOTMode=on", "-XX:AOTCache=hello.aot", "-cp", "other.jar") },
                { "Serial GC로 실행", L("-XX:AOTCache=hello.aot", "-XX:+UseSerialGC", "-cp", "app.jar") },
                { "ZGC로 실행", L("-XX:AOTCache=hello.aot", "-XX:+UseZGC", "-cp", "app.jar") },
                { "CRaC 옵션(이 JDK엔 없음)", L("-XX:CRaCCheckpointTo=cr", "-cp", "app.jar") } };
        for (Object[] c : cases) {
            @SuppressWarnings("unchecked") List<String> args = (List<String>) c[0 + 1];
            Run r = run(with(args, "App", "hello"));
            Run cl = run(with(args, "-Xlog:class+load", "App", "hello"));
            String src = cl.out().stream().filter(l -> l.contains(" App source:")).map(l -> l.replaceAll(".*source: ", "")).findFirst().orElse("-");
            String msg = r.out().stream().filter(l -> l.contains("[aot]") || l.contains("Error") || l.contains("Unrecognized")).map(l -> l.replaceAll("^\\[[^]]*\\]", "").replaceAll("\\s+", " ").trim()).limit(2).reduce((x, y) -> x + " / " + y).orElse("");
            System.out.printf("   %-26s 종료 코드 %d · 출력 %-5s · App 출처: %-22s %s%n", c[0], r.exit(), r.out().contains("hello") ? "hello" : "없음",
                    src.startsWith("shared") ? "아카이브" : src.startsWith("file:") ? "jar 파일" : src, msg.isEmpty() ? "" : "· " + msg);
        }
    }
}
