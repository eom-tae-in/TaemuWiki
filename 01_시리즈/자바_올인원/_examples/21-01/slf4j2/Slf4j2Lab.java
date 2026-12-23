import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import javax.tools.*;

// 진짜 SLF4J 2 · Logback · Log4j 2로 21-01의 규칙을 확인 (먼저: mvn -q dependency:copy)
public class Slf4j2Lab {
    static final Path JARS = Path.of("build/jars"), OUT = Path.of("build/classes");
    static final String API2 = "slf4j-api-2.0.20", API1 = "slf4j-api-1.7.36", LB = "logback-classic-1.6.10 logback-core-1.6.10",
            LB12 = "logback-classic-1.2.13 logback-core-1.2.13", L4 = "log4j-slf4j2-impl-2.26.1 log4j-core-2.26.1 log4j-api-2.26.1";

    static String run(String jars, String main, String... jvm) throws Exception {
        String cp = OUT + ":" + Arrays.stream(jars.split(" ")).map(j -> JARS.resolve(j + ".jar").toString()).collect(Collectors.joining(":"));
        List<String> cmd = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"), "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-Dfile.encoding=UTF-8"));
        cmd.addAll(List.of(jvm)); cmd.addAll(List.of("-cp", cp, "demo." + main));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().keySet().removeIf(k -> k.equals("JAVA_TOOL_OPTIONS") || k.equals("_JAVA_OPTIONS"));
        Process p = pb.start();
        String s = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return s;
    }
    static void show(String title, String out, int max) {
        System.out.println(title);
        out.lines().limit(max).map(l -> l.replaceAll("jar:file:[^\\]]*/([^/\\]]+\\.jar)!", "jar:…/$1!")).forEach(l -> System.out.println("  " + l));
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(OUT);
        String cp; try (var s = Files.list(JARS)) { cp = s.map(Path::toString).filter(x -> !x.contains("1.7.36") && !x.contains("1.2.13")).collect(Collectors.joining(":")); }
        List<String> src; try (var s = Files.list(Path.of("src/demo"))) { src = s.map(Path::toString).sorted().toList(); }
        List<String> opt = new ArrayList<>(List.of("-d", OUT.toString(), "-cp", cp, "-proc:none", "-nowarn", "-encoding", "UTF-8")); opt.addAll(src);
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, opt.toArray(String[]::new)) != 0) return;
        String plain = "-Dlogback.configurationFile=conf/plain.xml", l4plain = "-Dlog4j2.configurationFile=conf/log4j-plain.xml";

        System.out.println("⑧ SLF4J 2의 provider 찾기");
        show("(a) slf4j-api 2.0.20만", run(API2, "Say"), 9);
        show("(b) + Logback 1.6.10", run(API2 + " " + LB, "Say", plain), 9);
        show("(c) + Logback, Log4j 2 순서", run(API2 + " " + LB + " " + L4, "Say", plain, l4plain), 9);
        show("(d) + Log4j 2, Logback 순서", run(API2 + " " + L4 + " " + LB, "Say", plain, l4plain), 9);
        show("(e) (d)에 -Dslf4j.provider로 고르기", run(API2 + " " + L4 + " " + LB, "Say", plain, l4plain, "-Dslf4j.provider=ch.qos.logback.classic.spi.LogbackServiceProvider"), 9);
        show("(f) slf4j-api 2.0.20 + Logback 1.2.13 (1.7용)", run(API2 + " " + LB12, "Say", plain), 9);
        show("(g) slf4j-api 1.7.36 + Logback 1.6.10 (2.0용)", run(API1 + " " + LB, "Say", plain), 9);

        System.out.println("\n⑨ 유창한 API — 꺼진 DEBUG 1000번");
        show("", run(API2 + " " + LB, "Fluent", plain), 20);

        System.out.println("\n⑩ Logback의 로거 나무 (conf/tree.xml)");
        show("", run(API2 + " " + LB, "Tree", "-Dlogback.configurationFile=conf/tree.xml"), 20);
        show("", run(API2 + " " + LB, "Gc", plain), 20);

        System.out.println("\n⑪ 빙글빙글 조합");
        show("jul-to-slf4j + slf4j-jdk14", run(API2 + " jul-to-slf4j-2.0.20 slf4j-jdk14-2.0.20", "Loop"), 14);
        show("log4j-over-slf4j + slf4j-reload4j", run(API2 + " log4j-over-slf4j-2.0.20 slf4j-reload4j-2.0.20", "Say"), 9);

        System.out.println("\n⑫ System.Logger를 SLF4J로 (slf4j-jdk-platform-logging)");
        show("", run(API2 + " " + LB + " slf4j-jdk-platform-logging-2.0.20", "SysLog", plain), 9);

        System.out.println("\n⑬ 호출 위치의 비용 (20만 건 × 5회차 중 가장 빠른 회차, 숫자는 실행마다 조금씩 다름)");
        for (String[] k : new String[][] { { "Logback", API2 + " " + LB, "-Dlogback.configurationFile=conf/" }, { "Log4j 2", API2 + " " + L4, "-Dlog4j2.configurationFile=conf/log4j-" } })
            System.out.printf("  %-8s 위치 없음 %5s ns/건   클래스·메서드·줄 %5s ns/건%n", k[0], run(k[1], "Caller", k[2] + "nocaller.xml").strip(), run(k[1], "Caller", k[2] + "caller.xml").strip());
    }
}
