import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/**
 * 27-18 마이그레이션 — 자바 8 스타일로 짠 작은 "레거시 앱"을 --release 8로 빌드한 뒤,
 * ① 정적 분석(jdeps·jdeprscan·jnativescan), ② --release 11·17·21·25로 다시 컴파일, ③ JDK 21·25에서 그대로 실행,
 * ④ 고친 실행 옵션으로 다시 실행, ⑤ 옛 시동 옵션 검사. 이 컴퓨터엔 JDK 21·25만 있어서 8·11·17은 --release로만 확인해요.
 * 파일은 work/에만 두고 지워요.
 */
public class MigrationLab {
    static final Path W = Path.of("work");
    static final String JAVA25 = ProcessHandle.current().info().command().orElseThrow();
    static final Path HOME25 = Path.of(JAVA25).getParent().getParent();
    static final Path HOME21 = Path.of("/usr/lib/jvm/java-21-openjdk-amd64");

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            Path jar = buildLegacy();
            staticChecks(jar);
            recompile();
            runAsIs(jar);
            runFixed(jar);
            jvmOptions(jar);
        } finally {
            clean();
        }
    }

    record Out(String text, int rc) { }

    static Out run(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Out(out.strip(), p.waitFor());
    }

    static Out run(String... cmd) throws Exception { return run(List.of(cmd)); }

    static String javac(Path out, String... args) {
        List<String> a = new ArrayList<>(List.of("-Xlint:-options", "-d", out.toString()));
        a.addAll(List.of(args));
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), a.toArray(String[]::new));
        return rc + "|" + err;
    }

    static final String LEGACY = """
            package legacy;

            import java.lang.reflect.Field;
            import java.nio.charset.Charset;
            import java.util.ArrayList;
            import java.util.List;

            /** 자바 8 시절에 흔하던 습관을 모은 작은 앱이에요. */
            public class App {
                static final List<String> report = new ArrayList<>();

                static void check(String name, Runnable r) {
                    try { r.run(); }
                    catch (Throwable t) { report.add(name + " → " + t.getClass().getSimpleName()); }
                }

                public static void main(String[] args) throws Exception {
                    check("JAXB DatatypeConverter", () -> report.add("JAXB DatatypeConverter → " + javax.xml.bind.DatatypeConverter.printBase64Binary(new byte[] {1, 2, 3})));
                    check("String.value 깊은 리플렉션", () -> {
                        try { Field f = String.class.getDeclaredField("value"); f.setAccessible(true); report.add("String.value 깊은 리플렉션 → 열림"); }
                        catch (NoSuchFieldException e) { throw new RuntimeException(e); }
                    });
                    check("Nashorn 엔진", () -> report.add("Nashorn 엔진 → " + (new javax.script.ScriptEngineManager().getEngineByName("nashorn") == null ? "없음(null)" : "있음")));
                    check("Thread.stop()", () -> { Thread t = new Thread(() -> { }); t.stop(); report.add("Thread.stop() → 호출됨"); });
                    check("SecurityManager 설치", () -> { System.setSecurityManager(new SecurityManager()); report.add("SecurityManager 설치 → 됨"); });
                    check("기본 문자셋", () -> report.add("기본 문자셋 → " + Charset.defaultCharset() + ", \\"\\uAC00\\".getBytes() " + "\\uAC00".getBytes().length + "바이트"));
                    check("sun.misc.Unsafe 메모리", () -> {
                        try {
                            Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
                            f.setAccessible(true);
                            Object u = f.get(null);
                            long m = (Long) u.getClass().getMethod("allocateMemory", long.class).invoke(u, 8L);
                            u.getClass().getMethod("freeMemory", long.class).invoke(u, m);
                            report.add("sun.misc.Unsafe 메모리 → 동작");
                        } catch (Exception e) { throw new RuntimeException(e); }
                    });
                    check("new Integer(5) == valueOf(5)", () -> report.add("new Integer(5) == valueOf(5) → " + (new Integer(5) == Integer.valueOf(5))));
                    StringBuilder gc = new StringBuilder();
                    for (java.lang.management.GarbageCollectorMXBean b : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) gc.append(b.getName()).append(',');
                    report.add("GC → " + gc);
                    for (String s : report) System.out.println(s);
                }
            }
            """;

    static Path buildLegacy() throws Exception {
        System.out.println("레거시 앱(자바 8 습관 9가지)을 javac --release 8로 빌드");
        Path src = W.resolve("legacy/src/legacy");
        Files.createDirectories(src);
        Files.writeString(src.resolve("App.java"), LEGACY);
        String r = javac(W.resolve("legacy/cls"), "--release", "8", src.resolve("App.java").toString());
        System.out.println("  --release 8 → 종료 코드 " + r.substring(0, r.indexOf('|')) + ", 경고 " + r.lines().filter(l -> l.contains("warning")).count() + "줄");
        Path jar = W.resolve("legacy/legacy.jar");
        ToolProvider.findFirst("jar").orElseThrow().run(System.out, System.err, "cf", jar.toString(), "-C", W.resolve("legacy/cls").toString(), ".");
        Out v = run(HOME25.resolve("bin/javap").toString(), "-v", "-cp", jar.toString(), "legacy.App");
        System.out.println("  클래스 파일 " + v.text().lines().filter(l -> l.contains("major version")).findFirst().orElse("?").strip() + " (자바 8 = 52)");
        System.out.println();
        return jar;
    }

    // ---------- ① 정적 분석 ----------

    static void staticChecks(Path jar) throws Exception {
        System.out.println("① 정적 분석 — 실행하기 전에 jar만 보고 찾기(JDK 25의 도구)");
        Out deps = run(HOME25.resolve("bin/jdeps").toString(), "-s", jar.toString());
        System.out.println("  jdeps -s: " + String.join(" | ", deps.text().lines().map(String::strip).toList()));
        Out internals = run(HOME25.resolve("bin/jdeps").toString(), "--jdk-internals", jar.toString());
        System.out.println("  jdeps --jdk-internals: " + internals.text().lines().filter(l -> l.contains("->")).map(String::strip).findFirst().orElse("(없음)"));
        Out dep = run(HOME25.resolve("bin/jdeprscan").toString(), "--for-removal", jar.toString());
        System.out.println("  jdeprscan --for-removal: " + dep.text().lines().filter(l -> l.contains("deprecated")).count() + "곳 — "
                + String.join(", ", dep.text().lines().filter(l -> l.contains("deprecated")).map(l -> l.replaceAll(".*deprecated (class|method) ", "").replaceAll(" \\(forRemoval=true\\)", "").replaceAll("\\(.*", "")).distinct().toList()));
        Out ns = run(HOME25.resolve("bin/jnativescan").toString(), "--class-path", jar.toString());
        System.out.println("  jnativescan: " + (ns.text().isBlank() ? "(출력 없음)" : String.join(" ", ns.text().lines().map(String::strip).toList())));
        System.out.println();
    }

    // ---------- ② 다시 컴파일 ----------

    static void recompile() throws Exception {
        System.out.println("② 같은 소스를 --release 11 · 17 · 21 · 25로 다시 컴파일하면");
        Path src = W.resolve("legacy/src/legacy/App.java");
        for (String rel : List.of("11", "17", "21", "25")) {
            String r = javac(W.resolve("re" + rel), "--release", rel, src.toString());
            String rc = r.substring(0, r.indexOf('|'));
            List<String> errs = r.lines().filter(l -> l.contains("error:")).map(l -> l.replaceAll(".*error: ", "")).distinct().toList();
            long removal = r.lines().filter(l -> l.contains("[removal]")).count();
            System.out.println("  --release " + rel + " → 종료 코드 " + rc + (errs.isEmpty() ? "" : ", 오류 " + errs) + ", 제거 예정 경고 " + removal + "줄");
        }
        System.out.println();
    }

    // ---------- ③ 그대로 실행 ----------

    static void runAsIs(Path jar) throws Exception {
        System.out.println("③ --release 8로 만든 jar를 새 JDK에서 그대로 실행하면");
        for (String[] j : new String[][] {{"JDK 21", HOME21.resolve("bin/java").toString()}, {"JDK 25", JAVA25}}) {
            Out o = run(j[1], "-Dstdout.encoding=UTF-8", "-cp", jar.toString(), "legacy.App");
            long warn = o.text().lines().filter(l -> l.startsWith("WARNING")).count();
            System.out.println("  " + j[0] + " (WARNING " + warn + "줄):");
            o.text().lines().filter(l -> !l.startsWith("WARNING")).forEach(l -> System.out.println("    " + l));
        }
        System.out.println();
    }

    // ---------- ④ 고친 옵션 ----------

    static void runFixed(Path jar) throws Exception {
        System.out.println("④ 코드를 못 고칠 때의 임시 옵션 — JDK 25 + jaxb·nashorn 대체 라이브러리 없이 옵션만");
        List<String> cmd = new ArrayList<>(List.of(JAVA25, "-Dstdout.encoding=UTF-8", "--add-opens", "java.base/java.lang=ALL-UNNAMED",
                "--sun-misc-unsafe-memory-access=allow", "-cp", jar.toString(), "legacy.App"));
        Out o = run(cmd);
        long warn = o.text().lines().filter(l -> l.startsWith("WARNING")).count();
        System.out.println("  --add-opens java.base/java.lang=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow (WARNING " + warn + "줄):");
        o.text().lines().filter(l -> !l.startsWith("WARNING")).forEach(l -> System.out.println("    " + l));
        System.out.println("  (JAXB·Nashorn은 옵션으로 못 살려요 — 라이브러리를 넣거나 코드를 바꿔야 해요. Thread.stop·SecurityManager도 마찬가지예요)");
        System.out.println();
    }

    // ---------- ⑤ 시동 옵션 ----------

    static void jvmOptions(Path jar) throws Exception {
        System.out.println("⑤ 자바 8 시절의 시동 옵션 묶음을 새 JDK에 그대로 주면");
        String[] old = {"-XX:+UseConcMarkSweepGC", "-XX:MaxPermSize=256m", "-XX:+UseBiasedLocking", "-XX:+PrintGCDetails", "-Xloggc:work/gc.log"};
        for (String[] j : new String[][] {{"JDK 21", HOME21.resolve("bin/java").toString()}, {"JDK 25", JAVA25}}) {
            List<String> bad = new ArrayList<>();
            for (String o : old) {
                Out r = run(j[1], o, "-version");
                String first = r.text().lines().filter(l -> l.contains("Unrecognized") || l.contains("warning") || l.contains("deprecated") || l.contains("Error")).findFirst().orElse("");
                bad.add(o + "=" + (r.rc() != 0 ? "시작 실패" : first.isEmpty() ? "동작" : "경고"));
            }
            System.out.println("  " + j[0] + ": " + bad);
        }
        String[] modern = {"-XX:+UseG1GC", "-Xlog:gc*:file=work/gc.log", "-XX:MaxMetaspaceSize=256m"};
        List<String> cmd = new ArrayList<>(List.of(JAVA25));
        cmd.addAll(List.of(modern));
        cmd.add("-version");
        Out r = run(cmd);
        System.out.println("  바꾼 묶음 " + List.of(modern) + " → JDK 25 종료 코드 " + r.rc());
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
