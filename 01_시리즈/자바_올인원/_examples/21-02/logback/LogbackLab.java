import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import javax.tools.*;

// 진짜 Logback 1.6 · Log4j 2.26으로 21-02의 규칙을 확인 (먼저: mvn -q dependency:copy)
public class LogbackLab {
    static final Path JARS = Path.of("build/jars"), OUT = Path.of("build/classes");
    static final String LB = "slf4j-api logback-", L4 = "slf4j-api log4j- disruptor";

    static String run(String jars, String main, List<String> jvm, String... args) throws Exception {
        String cp; try (var s = Files.list(JARS)) {
            cp = OUT + ":" + s.filter(p -> Arrays.stream(jars.split(" ")).anyMatch(j -> p.getFileName().toString().startsWith(j))).map(Path::toString).sorted().collect(Collectors.joining(":")); }
        List<String> cmd = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"), "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-Dfile.encoding=UTF-8"));
        cmd.addAll(jvm); cmd.addAll(List.of("-cp", cp, "demo." + main)); cmd.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().keySet().removeIf(k -> k.equals("JAVA_TOOL_OPTIONS") || k.equals("_JAVA_OPTIONS"));
        Process p = pb.start();
        String s = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return s;
    }
    static void show(String title, String out) { System.out.println("── " + title); out.lines().forEach(l -> System.out.println("  " + l)); }
    static List<String> lb(String c, String... more) { return Stream.concat(Stream.of("-Dlogback.configurationFile=conf/" + c + ".xml"), Stream.of(more)).toList(); }
    static List<String> l4(String c, String... more) { return Stream.concat(Stream.of("-Dlog4j2.configurationFile=conf/log4j-" + c + ".xml"), Stream.of(more)).toList(); }

    static void crash(String name, String jars, List<String> jvm, String how) throws Exception {
        Path f = Files.createTempFile("crash", ".log");
        List<String> opt = new ArrayList<>(jvm); opt.add("-Dout=" + f);
        String ns = run(jars, "Crash", opt, how).strip();
        long lines; try (var s = Files.lines(f, StandardCharsets.UTF_8)) { lines = s.filter(l -> l.contains("처리")).count(); } catch (Exception e) { lines = -1; }
        System.out.printf("  %-44s 호출 쪽 %,6d ns/건 → 남은 줄 %,6d / 50,000%n", name, Long.parseLong(ns), lines);
        Files.delete(f);
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(OUT);
        String cp; try (var s = Files.list(JARS)) { cp = s.map(Path::toString).collect(Collectors.joining(":")); }
        List<String> opt = new ArrayList<>(List.of("-d", OUT.toString(), "-cp", cp, "-proc:none", "-nowarn", "-encoding", "UTF-8"));
        try (var s = Files.list(Path.of("src/demo"))) { s.map(Path::toString).sorted().forEach(opt::add); }
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, opt.toArray(String[]::new)) != 0) return;

        System.out.println("⑥ MDC와 스레드 풀");
        show("Logback 1.6.10", run(LB, "Mdc", lb("mdc")));
        show("Log4j 2.26.1 (기본)", run(L4, "Mdc", l4("mdc")));
        show("Log4j 2.26.1 + -Dlog4j2.isThreadContextMapInheritable=true", run(L4, "Mdc", l4("mdc", "-Dlog4j2.isThreadContextMapInheritable=true")));

        System.out.println("\n⑦ 로그 주입");
        show("Logback", run(LB, "Inject", lb("inject")));
        show("Log4j 2", run(L4, "Inject", l4("inject")));

        System.out.println("\n⑧ 예외 남기기");
        show("Logback", run(LB, "Exc", lb("exc")));
        show("Log4j 2", run(L4, "Exc", l4("exc")));

        System.out.println("\n⑨ AsyncAppender의 큐(256칸)가 넘칠 때 (느린 출력, 숫자는 실행마다 조금씩 다름)");
        System.out.print("  기본 (20% 남으면 INFO 버림)          "); System.out.print(run(LB, "Full", lb("mdc"), "-", "false"));
        System.out.print("  discardingThreshold=0               "); System.out.print(run(LB, "Full", lb("mdc"), "0", "false"));
        System.out.print("  discardingThreshold=0, neverBlock   "); System.out.print(run(LB, "Full", lb("mdc"), "0", "true"));

        System.out.println("\n⑩ 5만 건 찍고 끝내기 (숫자는 실행마다 다름)");
        crash("Logback 동기, halt", LB, lb("sync"), "halt");
        crash("Logback 비동기, halt", LB, lb("async"), "halt");
        crash("Logback 비동기, exit", LB, lb("async"), "exit");
        crash("Logback 비동기 + <shutdownHook/>, exit", LB, lb("async-hook"), "exit");
        List<String> l4async = l4("file", "-Dlog4j2.contextSelector=org.apache.logging.log4j.core.async.AsyncLoggerContextSelector");
        crash("Log4j 2 동기, halt", L4, l4("file"), "halt");
        crash("Log4j 2 비동기 로거, halt", L4, l4async, "halt");
        crash("Log4j 2 비동기 로거, exit", L4, l4async, "exit");
    }
}
