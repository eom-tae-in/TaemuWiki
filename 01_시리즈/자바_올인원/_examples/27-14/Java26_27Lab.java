import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;

/**
 * 27-14 Java 26·27 — 26·27이 바꾼 것의 "출발점"을 JDK 25·21에서 재요. 26·27에서 달라진 뒤는 After26_27.java가 봐요.
 * ① final 필드를 리플렉션으로 바꾸기(26 JEP 500의 대상), ② 애플릿 API(26 JEP 504로 제거), ③ HttpClient 버전(26 JEP 517 HTTP/3),
 * ④ AOT 캐시와 ZGC(26 JEP 516), ⑤ CPU 1개에서 고르는 GC(27 JEP 523), ⑥ 객체 헤더 기본값(27 JEP 534),
 * ⑦ TLS 키 교환 그룹(27 JEP 527), ⑧ JFR에 남는 비밀번호(27 JEP 536), ⑨ 미리보기 StableValue(26·27에서 Lazy Constants로). 파일은 work/에만 두고 지워요.
 */
public class Java26_27Lab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();
    static final String J21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/java";

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            finalFields();
            applet();
            httpVersions();
            aotWithZgc();
            gcErgonomics();
            headersDefault();
            tlsGroups();
            jfrSecrets();
            stableValue();
        } finally {
            clean();
        }
    }

    record Out(String text, int rc, long ms) { }

    static Out run(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        long t = System.nanoTime();
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int rc = p.waitFor();
        return new Out(out.strip(), rc, (System.nanoTime() - t) / 1_000_000);
    }

    static Out run(String... cmd) throws Exception { return run(List.of(cmd)); }

    static String compile(Path out, String... args) {
        List<String> a = new ArrayList<>(List.of("-Xlint:-options", "-nowarn", "-d", out.toString()));
        a.addAll(List.of(args));
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), a.toArray(String[]::new));
        return rc == 0 ? "" : err.toString().lines().filter(l -> l.contains("error")).findFirst().orElse("오류");
    }

    // ---------- ① final 필드 ----------

    static void finalFields() throws Exception {
        System.out.println("① final 필드를 리플렉션으로 바꾸면 — 26(JEP 500)이 경고하기 시작한 동작의 지금 모습");
        Path d = W.resolve("ff");
        Files.createDirectories(d);
        Files.writeString(d.resolve("FF.java"), """
                import java.lang.reflect.Field;
                public class FF {
                    static class Cfg { private final int port; Cfg(int p) { port = p; } }
                    record R(int v) { }
                    static final int K = Integer.parseInt("1");
                    public static void main(String[] a) throws Exception {
                        Cfg c = new Cfg(8080);
                        Field f = Cfg.class.getDeclaredField("port");
                        f.setAccessible(true);
                        f.setInt(c, 9090);
                        String s, r;
                        try { Field sf = FF.class.getDeclaredField("K"); sf.setAccessible(true); sf.setInt(null, 2); s = "바뀜"; } catch (IllegalAccessException e) { s = "IllegalAccessException"; }
                        try { Field rf = R.class.getDeclaredField("v"); rf.setAccessible(true); rf.setInt(new R(1), 2); r = "바뀜"; } catch (IllegalAccessException e) { r = "IllegalAccessException"; }
                        System.out.print("final 인스턴스 필드 8080 → " + f.getInt(c) + " | static final → " + s + " | record 필드 → " + r);
                    }
                }
                """);
        compile(d, "--release", "21", d.resolve("FF.java").toString());
        for (String[] j : new String[][] {{"JDK 21", J21}, {"JDK 25", JAVA}}) {
            if (!Files.exists(Path.of(j[1]))) continue;
            Out o = run(j[1], "-Dstdout.encoding=UTF-8", "-cp", d.toString(), "FF");
            long warn = o.text().lines().filter(l -> l.startsWith("WARNING")).count();
            System.out.println("  " + j[0] + " → " + o.text().lines().filter(l -> !l.startsWith("WARNING")).findFirst().orElse("") + " | WARNING " + warn + "줄");
        }
        System.out.println("  JDK 25 --illegal-final-field-mutation=deny → " + run(JAVA, "--illegal-final-field-mutation=deny", "-version").text().lines().findFirst().orElse(""));
        System.out.println();
    }

    // ---------- ② 애플릿 ----------

    static void applet() throws Exception {
        System.out.println("② 애플릿 API — 9 사용 중단 → 17 제거 예고 → 26 제거(JEP 504)");
        long n;
        FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
        try (Stream<Path> s = Files.list(jrt.getPath("/modules/java.desktop/java/applet"))) {
            n = s.filter(p -> p.toString().endsWith(".class")).count();
        }
        Path d = W.resolve("applet");
        Files.createDirectories(d);
        Files.writeString(d.resolve("A.java"), "public class A extends java.applet.Applet { }");
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), "-d", d.toString(), d.resolve("A.java").toString());
        System.out.println("  JDK 25의 java.applet 패키지 클래스 " + n + "개 | extends Applet 컴파일 → 종료 코드 " + rc + ", "
                + err.toString().lines().filter(l -> l.contains("warning")).findFirst().orElse("").replaceAll(".*warning: ", "warning: "));
        System.out.println();
    }

    // ---------- ③ HttpClient ----------

    static void httpVersions() {
        System.out.println("③ HttpClient의 버전 — 26(JEP 517)에서 HTTP_3이 더해져요(기본은 계속 HTTP_2)");
        System.out.println("  JDK 25 HttpClient.Version.values() → " + java.util.Arrays.toString(java.net.http.HttpClient.Version.values())
                + " | 기본 클라이언트 " + java.net.http.HttpClient.newHttpClient().version());
        String opt;
        try { Class.forName("java.net.http.HttpOption"); opt = "있음"; } catch (ClassNotFoundException e) { opt = "없음(26에서 추가)"; }
        System.out.println("  java.net.http.HttpOption 클래스 → " + opt);
        System.out.println();
    }

    // ---------- ④ AOT + ZGC ----------

    static void aotWithZgc() throws Exception {
        System.out.println("④ AOT 캐시와 GC — 25에선 GC가 바뀌면 캐시를 못 쓰고, ZGC로 만든 캐시엔 힙 객체가 빠져요(26 JEP 516이 바꾼 것은 ⑭)");
        Path d = W.resolve("aot");
        Files.createDirectories(d.resolve("src"));
        Files.writeString(d.resolve("src/App.java"), """
                import java.util.*;
                import java.util.stream.*;
                public class App {
                    public static void main(String[] a) {
                        var m = IntStream.range(0, 5000).boxed().collect(Collectors.groupingBy(i -> i % 7, TreeMap::new, Collectors.counting()));
                        System.out.print(m.size());
                    }
                }
                """);
        compile(d.resolve("cls"), d.resolve("src/App.java").toString());
        Path jar = d.resolve("app.jar");
        ToolProvider.findFirst("jar").orElseThrow().run(System.out, System.err, "cf", jar.toString(), "-C", d.resolve("cls").toString(), ".");
        Path g1 = d.resolve("g1.aot"), z = d.resolve("z.aot");
        run(JAVA, "-XX:+UseG1GC", "-XX:AOTCacheOutput=" + g1, "-cp", jar.toString(), "App");
        run(JAVA, "-XX:+UseZGC", "-XX:AOTCacheOutput=" + z, "-cp", jar.toString(), "App");
        System.out.printf("  캐시 크기: G1로 만든 것 %.1fMB | ZGC로 만든 것 %.1fMB%n", Files.size(g1) / 1048576.0, Files.size(z) / 1048576.0);
        Out cross = run(JAVA, "-XX:+UseZGC", "-XX:AOTCache=" + g1, "-cp", jar.toString(), "App");
        System.out.println("  G1 캐시를 ZGC로 실행 → " + cross.text().lines().filter(l -> l.contains("warning") || l.contains("error")).findFirst().orElse("(메시지 없음)").replaceAll("^\\[[^]]*\\]", "").strip()
                + " | 앱 결과 " + cross.text().lines().reduce((x, y) -> y).orElse(""));
        Files.deleteIfExists(g1);
        Files.deleteIfExists(z);
        System.out.println();
    }

    // ---------- ⑤ GC 고르기 ----------

    static void gcErgonomics() throws Exception {
        System.out.println("⑤ JVM이 스스로 고르는 GC — 27(JEP 523) 전까지는 '서버급 기계'가 아니면 Serial");
        Path d = W.resolve("gc");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Pick.java"), """
                public class Pick {
                    static Object sink;
                    public static void main(String[] a) {
                        var n = new java.util.ArrayList<String>();
                        for (var b : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) n.add(b.getName());
                        long t = System.nanoTime();
                        java.util.List<int[]> live = new java.util.ArrayList<>();
                        for (int i = 0; i < 3_000_000; i++) { sink = new int[16]; if (i % 100 == 0) live.add(new int[64]); }
                        long gcs = 0, gcMs = 0;
                        for (var b : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) { gcs += b.getCollectionCount(); gcMs += b.getCollectionTime(); }
                        System.out.print(n + " CPU=" + Runtime.getRuntime().availableProcessors() + " 할당 " + (System.nanoTime() - t) / 1_000_000 + "ms GC " + gcs + "번/" + gcMs + "ms");
                    }
                }
                """);
        compile(d, d.resolve("Pick.java").toString());
        String[][] cases = {{"JDK 25 기본"}, {"JDK 25 -XX:ActiveProcessorCount=1", "-XX:ActiveProcessorCount=1"},
                {"JDK 25 CPU 1개 + -XX:+UseG1GC(27의 기본)", "-XX:ActiveProcessorCount=1", "-XX:+UseG1GC"}};
        for (String[] c : cases) {
            List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8", "-Xmx256m"));
            for (int i = 1; i < c.length; i++) cmd.add(c[i]);
            cmd.addAll(List.of("-cp", d.toString(), "Pick"));
            System.out.println("  " + c[0] + " → " + run(cmd).text());
        }
        System.out.println();
    }

    // ---------- ⑥ 객체 헤더 ----------

    static void headersDefault() throws Exception {
        System.out.println("⑥ Compact Object Headers의 기본값 — 25는 꺼짐(옵션), 27(JEP 534)부터 켜짐");
        Out flags = run(JAVA, "-XX:+PrintFlagsFinal", "-version");
        String line = flags.text().lines().filter(l -> l.contains(" UseCompactObjectHeaders ")).findFirst().orElse("?").replaceAll("\\s+", " ").strip();
        System.out.println("  JDK 25 -XX:+PrintFlagsFinal → " + line + " (27-13에서 켜면 new Object()가 16 → 8바이트였어요)");
        System.out.println();
    }

    // ---------- ⑦ TLS ----------

    static void tlsGroups() throws Exception {
        System.out.println("⑦ TLS 1.3 키 교환 그룹 — 27(JEP 527)의 X25519MLKEM768(하이브리드)은 25.0.5 업데이트에도 들어왔어요");
        var p = javax.net.ssl.SSLContext.getDefault().getDefaultSSLParameters();
        System.out.println("  JDK " + Runtime.version().toString().replaceAll("[+-].*", "") + " 기본 named groups → " + List.of(p.getNamedGroups()));
        Path d = W.resolve("tls");
        Files.createDirectories(d);
        Files.writeString(d.resolve("NG.java"), "public class NG { public static void main(String[] a) throws Exception { System.out.print(java.util.List.of(javax.net.ssl.SSLContext.getDefault().getDefaultSSLParameters().getNamedGroups())); } }");
        compile(d, d.resolve("NG.java").toString());
        System.out.println("  -Djdk.tls.namedGroups=NoSuchGroup,x25519 → " + run(JAVA, "-Djdk.tls.namedGroups=NoSuchGroup,x25519", "-cp", d.toString(), "NG").text() + " (모르는 이름은 조용히 빠져요)");
        System.out.println();
    }

    // ---------- ⑧ JFR ----------

    static void jfrSecrets() throws Exception {
        System.out.println("⑧ JFR 기록에 남는 비밀 — 27(JEP 536)부터 비밀번호·토큰처럼 보이는 값은 [REDACTED]");
        Path d = W.resolve("jfr");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Tiny.java"), "public class Tiny { public static void main(String[] a) { System.out.print(\"ok\"); } }");
        compile(d, d.resolve("Tiny.java").toString());
        Path rec = d.resolve("r.jfr");
        run(JAVA, "-Ddb.password=hunter2-fake", "-XX:StartFlightRecording:filename=" + rec, "-cp", d.toString(), "Tiny");
        List<String> hits = new ArrayList<>();
        for (RecordedEvent e : RecordingFile.readAllEvents(rec)) {
            String name = e.getEventType().getName();
            if (name.equals("jdk.InitialSystemProperty") && "db.password".equals(e.getString("key"))) hits.add(name + " value=" + e.getString("value"));
            if (name.equals("jdk.JVMInformation") && e.getString("jvmArguments").contains("hunter2")) hits.add(name + " jvmArguments에 그대로");
        }
        System.out.println("  JDK 25, -Ddb.password=hunter2-fake로 실행한 기록 → " + hits);
        Files.deleteIfExists(rec);
        System.out.println();
    }

    // ---------- ⑨ StableValue ----------

    static void stableValue() throws Exception {
        System.out.println("⑨ 미리보기는 이름도 바뀌어요 — 25의 StableValue(JEP 502) → 26 Lazy Constants(JEP 526) → 27 3차 미리보기(JEP 531)");
        Path d = W.resolve("sv");
        Files.createDirectories(d);
        Files.writeString(d.resolve("SV.java"), """
                public class SV {
                    static final StableValue<String> CFG = StableValue.of();
                    static int calls;
                    static String cfg() { return CFG.orElseSet(() -> { calls++; return "loaded"; }); }
                    public static void main(String[] a) { System.out.print(cfg() + " " + cfg() + " 계산 " + calls + "번, isSet=" + CFG.isSet()); }
                }
                """);
        String r = compile(d, "--release", "25", "--enable-preview", d.resolve("SV.java").toString());
        System.out.println("  JDK 25 --enable-preview 컴파일 " + (r.isEmpty() ? "성공" : r) + " → 실행 " + run(JAVA, "-Dstdout.encoding=UTF-8", "--enable-preview", "-cp", d.toString(), "SV").text().lines()
                .filter(l -> !l.startsWith("WARNING") && !l.isBlank()).findFirst().orElse(""));
        String nopre = compile(d.resolve("x"), "--release", "25", d.resolve("SV.java").toString());
        System.out.println("  미리보기를 안 켜면 → " + nopre.replace(d.resolve("SV.java").toString(), "SV.java"));
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
