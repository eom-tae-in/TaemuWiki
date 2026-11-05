import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * 21-01 로깅의 역사와 구조 — JUL, System.Logger, SLF4J 바인딩과 브리지, 꺼진 로그의 비용
 *   java -Dstdout.encoding=UTF-8 LogLab.java
 *   SLF4J 1.7.36 API·브리지는 설치된 Gradle의 lib에서, 바인딩은 Maven의 maven-slf4j-provider(slf4j-simple 기반)를 씀
 */
public class LogLab {
    static final Path W = Path.of("work").toAbsolutePath();
    static final String BIN = Path.of(System.getProperty("java.home"), "bin").toString();
    static final Path GL = Path.of(System.getProperty("gradleLib", "/opt/gradle-8.14.3/lib")), ML = Path.of(System.getProperty("mavenLib", "/opt/maven/lib"));
    static final String API = GL.resolve("slf4j-api-1.7.36.jar").toString();
    static final String BRIDGES = Stream.of("jul-to-slf4j-1.7.36.jar", "jcl-over-slf4j-1.7.36.jar", "log4j-over-slf4j-1.7.36.jar").map(j -> GL.resolve(j).toString()).collect(Collectors.joining(":"));
    static final String MAVEN_BIND = ML.resolve("maven-slf4j-provider-3.9.11.jar") + ":" + ML.resolve("maven-shared-utils-3.4.2.jar");   // 바인딩 + 색 출력용 의존성
    static final String GRADLE_BIND = GL.resolve("gradle-logging-8.14.3.jar").toString();

    public static void main(String[] a) throws Exception {
        clean(W);
        run(W, BIN + "/javac", "-encoding", "UTF-8", "-cp", API + ":" + BRIDGES, "-d", "classes",
                "../src/demo/JulDemo.java", "../src/demo/SysLoggerDemo.java", "../src/demo/Slf4jDemo.java", "../src/demo/BridgeDemo.java", "../src/demo/CostDemo.java", "../src/demo/PerfDemo.java", "../src/demo/WeakDemo.java");

        System.out.println("① JUL — 나무 구조와 두 단계 레벨 (형식: [레벨] 로거: 메시지)");
        show(java("classes", "-Djava.util.logging.SimpleFormatter.format=[%4$s] %3$s: %5$s%n", "demo.JulDemo"));
        System.out.println("   JUL 기본 형식(날짜는 가림):");
        show(java("classes", "demo.JulDemo").lines().filter(l -> l.contains("①") || l.contains("2026")).limit(2).collect(Collectors.joining("\n")));

        System.out.println("\n② System.Logger — 뒤에서 받는 구현");
        show(java("classes", "demo.SysLoggerDemo"));
        System.out.println("   --limit-modules java.base (java.logging 없음):");
        show(javaOpts(List.of("--limit-modules", "java.base"), "classes", "demo.SysLoggerDemo"));

        System.out.println("\n③ SLF4J — API와 바인딩");
        System.out.println("   (a) slf4j-api만:");
        show(java("classes:" + API, "demo.Slf4jDemo"));
        System.out.println("   (b) + maven-slf4j-provider:");
        show(java("classes:" + API + ":" + MAVEN_BIND, "demo.Slf4jDemo"));
        System.out.println("   (c) + maven 바인딩, gradle-logging 바인딩 (이 순서):");
        show(java("classes:" + API + ":" + MAVEN_BIND + ":" + GRADLE_BIND, "demo.Slf4jDemo"));
        System.out.println("   (d) 순서만 바꿈: gradle-logging 먼저:");
        show(java("classes:" + API + ":" + GRADLE_BIND + ":" + MAVEN_BIND, "demo.Slf4jDemo"));
        System.out.println("   (e) maven 바인딩 + -Dorg.slf4j.simpleLogger.defaultLogLevel=debug:");
        show(javaOpts(List.of("-Dorg.slf4j.simpleLogger.defaultLogLevel=debug"), "classes:" + API + ":" + MAVEN_BIND, "demo.Slf4jDemo"));

        System.out.println("\n④ 브리지 — 다섯 API, 출구 하나 (jul-to-slf4j · jcl-over-slf4j · log4j-over-slf4j)");
        show(java("classes:" + API + ":" + BRIDGES + ":" + MAVEN_BIND, "demo.BridgeDemo"));

        System.out.println("\n⑤ 꺼진 로그의 비용 — 1000번 호출 중 몇 번 일했나");
        show(java("classes:" + API + ":" + MAVEN_BIND, "demo.CostDemo"));

        System.out.println("\n⑥ 켜진 로그의 비용 — JUL 20만 건을 버리는 출력으로 (세 번째 회차)");
        show(java("classes", "demo.PerfDemo"));

        System.out.println("\n⑦ JUL 로거는 약한 참조 — 설정한 로거를 잡아 두지 않으면");
        show(java("classes", "demo.WeakDemo"));
    }

    static String java(String cp, String... args) throws Exception { return javaOpts(List.of(), cp, args); }
    static String javaOpts(List<String> opts, String cp, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(BIN + "/java", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8"));
        cmd.addAll(opts);
        cmd.addAll(List.of("-cp", cp));
        cmd.addAll(List.of(args));
        return run(W, cmd.toArray(String[]::new));
    }
    static void show(String out) {
        List<String> kept = new ArrayList<>();
        int frames = 0;
        for (String l : out.lines().toList()) {                       // 스택 트레이스는 블록마다 두 줄만
            if (l.startsWith("\tat ")) { if (frames++ < 2) kept.add(l); continue; }
            if (l.startsWith("\t... ")) continue;
            frames = 0;
            kept.add(l);
        }
        kept.stream().map(l -> l.replaceAll("(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec) \\d{1,2}, \\d{4} \\d{1,2}:\\d{2}:\\d{2} [AP]M", "<날짜>")
                        .replace(W + "/", "").replace(GL + "/", "").replace(ML + "/", ""))
                .forEach(l -> System.out.println("     | " + l));
    }
    static String run(Path dir, String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.lines().filter(l -> !l.startsWith("Picked up")).collect(Collectors.joining("\n"));
    }
    static void clean(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        Files.createDirectories(d);
    }
}
