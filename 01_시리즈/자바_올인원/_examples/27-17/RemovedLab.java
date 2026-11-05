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
 * 27-17 제거·폐기된 기능 — ① 클래스·메서드가 JDK 21과 25에 있나, ② 사라진 JVM 옵션이 경고인지 시작 실패인지,
 * ③ 사라진 명령줄 도구, ④ jdeprscan·jnativescan으로 내 코드에서 찾기. 파일은 work/에만 두고 지워요.
 */
public class RemovedLab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();
    static final Path HOME25 = Path.of(JAVA).getParent().getParent();
    static final Path HOME21 = Path.of("/usr/lib/jvm/java-21-openjdk-amd64");

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            apis();
            options();
            tools();
            scanners();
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

    static String compile(Path out, String... args) {
        List<String> a = new ArrayList<>(List.of("-Xlint:-options", "-nowarn", "-d", out.toString()));
        a.addAll(List.of(args));
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), a.toArray(String[]::new));
        return rc == 0 ? "" : err.toString().lines().filter(l -> l.contains("error")).findFirst().orElse("오류");
    }

    // ---------- ① 클래스·메서드 ----------

    static void apis() throws Exception {
        System.out.println("① 클래스·메서드가 있나 — JDK 21 | JDK 25 (Y 있음, N 없음)");
        Path d = W.resolve("probe");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Probe.java"), """
                public class Probe {
                    public static void main(String[] a) {
                        String[] cls = {
                            "java.applet.Applet", "javax.swing.JApplet", "java.lang.SecurityManager", "java.util.Observable",
                            "org.omg.CORBA.ORB", "javax.xml.bind.JAXBContext", "javax.activation.DataHandler", "javax.annotation.PostConstruct",
                            "jdk.nashorn.api.scripting.NashornScriptEngineFactory", "java.util.jar.Pack200", "java.rmi.activation.Activatable",
                            "java.lang.Compiler", "sun.misc.BASE64Encoder", "sun.misc.Unsafe" };
                        StringBuilder sb = new StringBuilder();
                        for (String c : cls) { String r; try { Class.forName(c); r = "Y"; } catch (Throwable t) { r = "N"; } sb.append(c).append('=').append(r).append('\\n'); }
                        String[][] ms = { {"java.lang.Thread", "stop"}, {"java.lang.Thread", "suspend"}, {"java.lang.Thread", "resume"}, {"java.lang.Thread", "countStackFrames"},
                            {"java.lang.ThreadGroup", "stop"}, {"java.lang.Runtime", "runFinalization"} };
                        for (String[] m : ms) { String r; try { Class.forName(m[0]).getMethod(m[1]); r = "Y"; } catch (Throwable t) { r = "N"; } sb.append(m[0].substring(10)).append('.').append(m[1]).append("()=").append(r).append('\\n'); }
                        String r; try { Class.forName("java.lang.System").getMethod("runFinalizersOnExit", boolean.class); r = "Y"; } catch (Throwable t) { r = "N"; }
                        sb.append("System.runFinalizersOnExit(boolean)=").append(r);
                        System.out.print(sb);
                    }
                }
                """);
        compile(d, "--release", "21", d.resolve("Probe.java").toString());
        List<String> a21 = run(HOME21.resolve("bin/java").toString(), "-cp", d.toString(), "Probe").text().lines().toList();
        List<String> a25 = run(JAVA, "-cp", d.toString(), "Probe").text().lines().toList();
        for (int i = 0; i < a25.size(); i++) {
            String name = a25.get(i).substring(0, a25.get(i).lastIndexOf('='));
            System.out.printf("  %-56s %s | %s%n", name, i < a21.size() ? a21.get(i).substring(a21.get(i).lastIndexOf('=') + 1) : "?", a25.get(i).substring(a25.get(i).lastIndexOf('=') + 1));
        }
        System.out.println();
    }

    // ---------- ② JVM 옵션 ----------

    static String classify(Out o) {
        String first = o.text().lines().filter(l -> l.contains("warning") || l.contains("Unrecognized") || l.contains("Error") || l.contains("Ignoring") || l.contains("obsolete"))
                .findFirst().orElse("");
        if (o.rc() != 0) return "시작 실패";
        if (!first.isEmpty()) return "경고 후 무시";
        return "동작";
    }

    static void options() throws Exception {
        System.out.println("② 사라진 JVM 옵션 — JDK 21 | JDK 25 (동작 / 경고 후 무시 / 시작 실패)");
        String[][] opts = {
                {"-XX:+UseConcMarkSweepGC", "CMS(14 제거)"}, {"-XX:+UseParallelOldGC", "ParallelOld(15 정리)"}, {"-XX:+UseBiasedLocking", "편향 락(15 예고 → 18 코드 삭제)"},
                {"-XX:MaxPermSize=256m", "PermGen(8에서 Metaspace로)"}, {"-XX:+AggressiveOpts", "공격적 최적화 묶음"}, {"-Xincgc", "증분 CMS"},
                {"-XX:+UseAOT", "jaotc AOT(17 제거)"}, {"--illegal-access=permit", "캡슐화 해제(17 제거)"}, {"-XX:-ZGenerational", "비세대별 ZGC(24 제거)"},
                {"-Djava.security.manager=allow", "Security Manager(24 비활성화)"}, {"--finalization=disabled", "finalize 끄기(18 추가)"},
                {"-XX:+UseCompactObjectHeaders", "압축 헤더(24 실험 → 25 정식)"},
        };
        for (String[] o : opts) {
            List<String> c25 = new ArrayList<>(List.of(JAVA));
            if (o[0].equals("-XX:-ZGenerational")) c25.add("-XX:+UseZGC");
            c25.add(o[0]);
            c25.add("-version");
            List<String> c21 = new ArrayList<>(List.of(HOME21.resolve("bin/java").toString()));
            if (o[0].equals("-XX:-ZGenerational")) c21.add("-XX:+UseZGC");
            c21.add(o[0]);
            c21.add("-version");
            System.out.printf("  %-34s %-38s %-12s | %s%n", o[0], o[1], classify(run(c21)), classify(run(c25)));
        }
        System.out.println();
    }

    // ---------- ③ 도구 ----------

    static void tools() {
        System.out.println("③ 사라진 명령줄 도구(bin/) — JDK 21 | JDK 25");
        String[][] t = {
                {"appletviewer", "애플릿 보기(11 제거)"}, {"javah", "JNI 헤더 생성(10 제거, javac -h로)"}, {"jhat", "힙 덤프 분석(9 제거)"},
                {"idlj", "CORBA IDL(11 제거)"}, {"orbd", "CORBA(11 제거)"}, {"wsimport", "JAX-WS(11 제거)"}, {"xjc", "JAXB(11 제거)"},
                {"jjs", "Nashorn 셸(15 제거)"}, {"pack200", "Pack200(14 제거)"}, {"rmid", "RMI Activation(17 제거)"}, {"jaotc", "AOT 컴파일러(17 제거)"},
                {"jrunscript", "스크립트 셸(엔진 없이 남음)"}, {"jwebserver", "간이 웹 서버(18 추가)"}, {"jnativescan", "네이티브 접근 검사(24 추가)"},
        };
        for (String[] x : t) {
            System.out.printf("  %-13s %-34s %s | %s%n", x[0], x[1], Files.exists(HOME21.resolve("bin").resolve(x[0])) ? "Y" : "N", Files.exists(HOME25.resolve("bin").resolve(x[0])) ? "Y" : "N");
        }
        System.out.println();
    }

    // ---------- ④ 찾는 도구 ----------

    static void scanners() throws Exception {
        System.out.println("④ 내 코드에서 찾기 — jdeprscan --for-removal, jnativescan(24)");
        Path d = W.resolve("scan");
        Files.createDirectories(d.resolve("src/legacy"));
        Files.writeString(d.resolve("src/legacy/Old.java"), """
                package legacy;
                public class Old extends java.applet.Applet {
                    @Override protected void finalize() { }
                    Object box() { return new Integer(5); }
                    void sandbox() { System.setSecurityManager(new SecurityManager()); }
                    void stopIt(Thread t) { t.stop(); }
                    long nativeLen() throws Throwable {
                        var linker = java.lang.foreign.Linker.nativeLinker();
                        var strlen = linker.downcallHandle(linker.defaultLookup().find("strlen").orElseThrow(),
                                java.lang.foreign.FunctionDescriptor.of(java.lang.foreign.ValueLayout.JAVA_LONG, java.lang.foreign.ValueLayout.ADDRESS));
                        return 0;
                    }
                    static { System.loadLibrary("zip"); }
                }
                """);
        compile(d.resolve("cls"), d.resolve("src/legacy/Old.java").toString());
        Path jar = d.resolve("legacy.jar");
        ToolProvider.findFirst("jar").orElseThrow().run(System.out, System.err, "cf", jar.toString(), "-C", d.resolve("cls").toString(), ".");
        String scan = run(HOME25.resolve("bin/jdeprscan").toString(), "--for-removal", jar.toString()).text();
        System.out.println("  jdeprscan --for-removal legacy.jar (제거 예정 API를 쓰는 곳):");
        scan.lines().filter(l -> l.contains("uses") || l.contains("overrides") || l.contains("extends")).map(l -> l.replace("class legacy/Old ", ""))
                .forEach(l -> System.out.println("    " + l));
        Out ns = run(HOME25.resolve("bin/jnativescan").toString(), "--class-path", jar.toString());
        System.out.println("  jnativescan --class-path legacy.jar (네이티브 접근하는 곳):");
        ns.text().lines().filter(l -> !l.isBlank()).forEach(l -> System.out.println("    " + l.replace(jar.toAbsolutePath().toString(), "legacy.jar").replace(jar.toString(), "legacy.jar")));
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
