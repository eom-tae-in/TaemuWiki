import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * 21-04 JUnit 5·6 — 플랫폼과 엔진: 직접 만든 미니 엔진을 런처와 Gradle에 꽂아 보기
 *   ① 엔진 없이 런처   ② 미니 엔진으로 찾기·실행   ③ Gradle useJUnitPlatform()이 같은 엔진을 돌림
 *   java -Dstdout.encoding=UTF-8 PlatformLab.java      (JUnit Platform 1.8.2 jar는 Gradle 설치 폴더 lib/plugins에서)
 */
public class PlatformLab {
    static final Path W = Path.of("work").toAbsolutePath();
    static final String BIN = Path.of(System.getProperty("java.home"), "bin").toString();
    static final Path PL = Path.of(System.getProperty("platformLib", "/opt/gradle-8.14.3/lib/plugins"));
    static final String PLATFORM = Stream.of("junit-platform-commons-1.8.2.jar", "junit-platform-engine-1.8.2.jar", "junit-platform-launcher-1.8.2.jar", "opentest4j-1.3.0.jar")
            .map(j -> PL.resolve(j).toString()).collect(Collectors.joining(":"));

    public static void main(String[] a) throws Exception {
        clean(W);
        // 미니 엔진 jar
        run(W, BIN + "/javac", "-encoding", "UTF-8", "--release", "21", "-cp", PLATFORM, "-d", "engine-classes",      // Gradle 8.14가 JDK 21에서 돌아서 (20-09)
                "../engine/mini/MiniTest.java", "../engine/mini/MiniBeforeEach.java", "../engine/mini/MiniValues.java", "../engine/mini/MiniEngine.java");
        Files.createDirectories(W.resolve("engine-classes/META-INF/services"));
        Files.copy(Path.of("engine/META-INF/services/org.junit.platform.engine.TestEngine"), W.resolve("engine-classes/META-INF/services/org.junit.platform.engine.TestEngine"));
        run(W, BIN + "/jar", "--create", "--file", "mini-engine.jar", "-C", "engine-classes", ".");
        // 테스트 클래스와 런처 프로그램
        run(W, BIN + "/javac", "-encoding", "UTF-8", "-cp", PLATFORM + ":mini-engine.jar", "-d", "test-classes", "../tests/shop/CalcTests.java");
        run(W, BIN + "/javac", "-encoding", "UTF-8", "-cp", PLATFORM, "-d", "runner", "../RunLauncher.java");

        System.out.println("① 엔진 jar 없이 런처만");
        show(java(PLATFORM + ":test-classes:runner", "RunLauncher"));
        System.out.println("\n② 미니 엔진을 클래스 경로에 넣으면");
        show(java(PLATFORM + ":mini-engine.jar:test-classes:runner", "RunLauncher"));

        System.out.println("\n③ Gradle test { useJUnitPlatform() } — 같은 엔진, 같은 테스트");
        Path g = W.resolve("gradle-proj");
        Files.createDirectories(g.resolve("src/test/java/shop"));
        Files.copy(Path.of("tests/shop/CalcTests.java"), g.resolve("src/test/java/shop/CalcTests.java"));
        Files.writeString(g.resolve("settings.gradle.kts"), "rootProject.name = \"shop\"\n");
        String files = Arrays.stream(PLATFORM.split(":")).map(p -> "\"" + p + "\"").collect(Collectors.joining(", "));
        Files.writeString(g.resolve("build.gradle.kts"), """
                plugins { java }
                dependencies {
                    testImplementation(files("%s"))
                    testImplementation(files(%s))
                }
                tasks.test {
                    useJUnitPlatform()
                    testLogging { events("passed", "failed"); showStackTraces = false }
                }
                """.formatted(W.resolve("mini-engine.jar"), files));
        String out = run(g, "gradle", "--offline", "--console=plain", "test");
        out.lines().filter(l -> l.contains(" > ") || l.contains("tests completed") || l.startsWith("    ") && l.contains(" at "))
                .forEach(l -> System.out.println("     | " + l.strip()));
        run(g, "gradle", "--stop");
    }

    static String java(String cp, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(BIN + "/java", "-Dstdout.encoding=UTF-8", "-cp", cp));
        cmd.addAll(List.of(args));
        return run(W, cmd.toArray(String[]::new));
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
    static String run(Path dir, String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int code = p.waitFor();
        if (code != 0 && (cmd[0].endsWith("javac") || cmd[0].endsWith("jar"))) throw new IllegalStateException(String.join(" ", cmd) + "\n" + out);
        return out.lines().filter(l -> !l.startsWith("Picked up")).collect(Collectors.joining("\n"));
    }
    static void clean(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        Files.createDirectories(d);
    }
}
