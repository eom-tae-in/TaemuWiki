import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * 21-02 로깅 실전 — MDC와 스레드, JSON 한 줄 로그와 로그 주입, 민감 정보, 예외 남기기, 비동기 로깅의 대가
 *   java -Dstdout.encoding=UTF-8 LogPracticeLab.java
 */
public class LogPracticeLab {
    static final Path W = Path.of("work").toAbsolutePath();
    static final String BIN = Path.of(System.getProperty("java.home"), "bin").toString();
    static final Path GL = Path.of(System.getProperty("gradleLib", "/opt/gradle-8.14.3/lib")), ML = Path.of(System.getProperty("mavenLib", "/opt/maven/lib"));
    static final String API = GL.resolve("slf4j-api-1.7.36.jar").toString();
    static final String BIND = ML.resolve("maven-slf4j-provider-3.9.11.jar") + ":" + ML.resolve("maven-shared-utils-3.4.2.jar");

    public static void main(String[] a) throws Exception {
        clean(W);
        run(BIN + "/javac", "-encoding", "UTF-8", "-cp", API, "-d", "classes",
                "../src/demo/MdcDemo.java", "../src/demo/JsonDemo.java", "../src/demo/MaskDemo.java", "../src/demo/ExceptionDemo.java", "../src/demo/AsyncDemo.java");
        String cp = "classes:" + API + ":" + BIND;
        System.out.println("① MDC와 스레드");
        show(java(cp, "demo.MdcDemo"));
        System.out.println("\n② 평문 vs JSON 한 줄 — 사용자 이름에 줄바꿈이 들어오면");
        show(java(cp, "demo.JsonDemo"));
        System.out.println("\n③ 민감 정보");
        show(java(cp, "demo.MaskDemo"));
        System.out.println("\n④ 예외를 남기는 네 가지 방법 (SLF4J 1.7 + simple 바인딩)");
        show(java(cp, "demo.ExceptionDemo"));
        System.out.println("\n⑤ 동기 vs 비동기 핸들러 — 5만 건 찍고 즉사(halt)하면 파일에 몇 줄?");
        for (int round = 0; round < 2; round++)
            for (String mode : List.of("sync", "async")) {
                Path f = W.resolve(mode + round + ".log");
                String out = java(cp, "demo.AsyncDemo", mode, f.toString()).strip();
                long lines;
                try (Stream<String> s = Files.lines(f)) { lines = s.count(); }
                System.out.printf("     | %s → 파일에 남은 줄 %,d / 50,000%n", out, lines);
            }
    }

    static String java(String cp, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(BIN + "/java", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp", cp));
        cmd.addAll(List.of(args));
        return run(cmd.toArray(String[]::new));
    }
    static void show(String out) {
        List<String> kept = new ArrayList<>();
        int frames = 0;
        for (String l : out.lines().toList()) {
            if (l.startsWith("\tat ")) { if (frames++ < 1) kept.add(l); continue; }
            if (l.startsWith("\t... ")) continue;
            frames = 0;
            kept.add(l);
        }
        kept.forEach(l -> System.out.println("     | " + l));
    }
    static String run(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(W.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.lines().filter(l -> !l.startsWith("Picked up")).collect(Collectors.joining("\n"));
    }
    static void clean(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        Files.createDirectories(d);
    }
}
