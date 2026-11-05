import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * 20-09 버전 호환성 — JDK 25로 컴파일하고 JDK 21·25로 실행해 보기
 *   ① 클래스 파일 버전과 --release   ② 새 JDK로 만든 클래스를 옛 JDK에서   ③ -source/-target vs --release
 *   ④ Multi-Release JAR   ⑤ 바이너리 호환 vs 소스 호환   ⑥ jdeprscan   ⑦ 미리보기 기능의 클래스 파일
 *   java -Dstdout.encoding=UTF-8 CompatLab.java        (JDK 25로 실행, JDK 21 경로는 -Djdk21=... 로 바꿀 수 있음)
 */
public class CompatLab {
    static final Path W = Path.of("work").toAbsolutePath();
    static final String J25 = Path.of(System.getProperty("java.home"), "bin").toString();
    static final String J21 = Path.of(System.getProperty("jdk21", "/usr/lib/jvm/java-21-openjdk-amd64"), "bin").toString();

    public static void main(String[] a) throws Exception {
        clean(W);
        classVersions();
        oldRuntime();
        sourceTargetVsRelease();
        multiRelease();
        binaryCompat();
        deprecation();
        preview();
    }

    // ── ① 클래스 파일 버전 ─────────────────────────────────
    static void classVersions() throws Exception {
        System.out.println("① 클래스 파일 버전 — 같은 Hello.java를 JDK 25의 javac로");
        write("v/Hello.java", "public class Hello { public static void main(String[] a) { System.out.println(\"안녕 \" + System.getProperty(\"java.specification.version\")); } }\n");
        for (String rel : List.of("", "21", "17", "11", "8")) {
            String out = rel.isEmpty() ? "v/def" : "v/r" + rel;
            List<String> cmd = new ArrayList<>(List.of(J25 + "/javac", "-d", out));
            if (!rel.isEmpty()) cmd.addAll(List.of("--release", rel));
            cmd.add("v/Hello.java");
            String msg = run(cmd).lines().filter(l -> l.contains("warning")).findFirst().map(l -> "   ⚠ " + l.replaceAll("^warning: \\[options\\] ", "")).orElse("");
            System.out.printf("   %-14s → major %d%s%n", rel.isEmpty() ? "(옵션 없음)" : "--release " + rel, major(W.resolve(out + "/Hello.class")), msg);
        }
        for (String jdk : List.of(J25, J21))
            System.out.println("   " + (jdk.equals(J25) ? "JDK 25" : "JDK 21") + " javac가 받는 --release: "
                    + run(List.of(jdk + "/javac", "--help")).lines().dropWhile(l -> !l.contains("Supported releases")).skip(1).findFirst().orElse("").strip());
    }

    // ── ② 옛 JDK에서 실행 ─────────────────────────────────
    static void oldRuntime() throws Exception {
        System.out.println("\n② JDK 21로 실행하면");
        for (String dir : List.of("v/def", "v/r21", "v/r8")) {
            String out = run(List.of(J21 + "/java", "-Dstdout.encoding=UTF-8", "-cp", dir, "Hello"));
            System.out.printf("   %-6s(major %d) → %s%n", dir.substring(2), major(W.resolve(dir + "/Hello.class")), firstMeaningful(out));
        }
    }

    // ── ③ -source/-target vs --release ────────────────────
    static void sourceTargetVsRelease() throws Exception {
        System.out.println("\n③ JDK 24에 생긴 API(Reader.of)를 쓰는 코드를 'Java 21용'으로");
        write("st/App.java", """
                public class App {
                    public static void main(String[] a) throws Exception {
                        System.out.println("시작");
                        System.out.println((char) java.io.Reader.of("자바").read());          // JDK 24+
                    }
                }
                """);
        String st = run(List.of(J25 + "/javac", "-source", "21", "-target", "21", "-d", "st/out", "st/App.java"));
        System.out.println("   javac -source 21 -target 21 → 컴파일 " + (Files.exists(W.resolve("st/out/App.class")) ? "성공" : "실패") + ", major " + major(W.resolve("st/out/App.class")));
        st.lines().filter(l -> l.contains("warning")).forEach(l -> System.out.println("     | " + l.strip()));
        System.out.println("   JDK 21로 실행:");
        run(List.of(J21 + "/java", "-Dstdout.encoding=UTF-8", "-cp", "st/out", "App")).lines().filter(l -> !l.startsWith("\tat ")).limit(3)
                .forEach(l -> System.out.println("     | " + l));
        String rel = run(List.of(J25 + "/javac", "--release", "21", "-d", "st/out2", "st/App.java"));
        System.out.println("   javac --release 21 → 컴파일 " + (Files.exists(W.resolve("st/out2/App.class")) ? "성공" : "실패"));
        rel.lines().filter(l -> l.contains("error") || l.contains("symbol:")).limit(2).forEach(l -> System.out.println("     | " + l.strip()));
        String exp = run(List.of(J25 + "/javac", "--release", "21", "--add-exports", "java.base/sun.nio.ch=ALL-UNNAMED", "-d", "st/out3", "st/App.java"));
        System.out.println("   --release 21 + --add-exports → " + exp.lines().filter(l -> l.contains("error")).findFirst().orElse("(오류 없음)").strip());
    }

    // ── ④ Multi-Release JAR ───────────────────────────────
    static void multiRelease() throws Exception {
        System.out.println("\n④ Multi-Release JAR — 기본은 Java 21용, Java 25에선 다른 구현");
        write("mr/base/app/Main.java", "package app;\npublic class Main { public static void main(String[] a) { System.out.println(Runtime.version().feature() + \"에서 → \" + Text.describe()); } }\n");
        write("mr/base/app/Text.java", "package app;\npublic class Text { public static String describe() { return \"기본 구현 (StringReader)\"; } }\n");
        write("mr/v25/app/Text.java", "package app;\npublic class Text { public static String describe() { return \"Java 25 구현 (Reader.of)\"; } }\n");
        run(List.of(J25 + "/javac", "--release", "21", "-d", "mr/c21", "mr/base/app/Main.java", "mr/base/app/Text.java"));
        run(List.of(J25 + "/javac", "--release", "25", "-cp", "mr/c21", "-d", "mr/c25", "mr/v25/app/Text.java"));
        String j = run(List.of(J25 + "/jar", "--create", "--file", "mr/mr.jar", "--main-class", "app.Main", "-C", "mr/c21", ".", "--release", "25", "-C", "mr/c25", "."));
        if (!j.isBlank()) System.out.println("   jar: " + j);
        System.out.println("   jar 안: " + run(List.of(J25 + "/jar", "tf", "mr/mr.jar")).lines().filter(l -> l.endsWith(".class") || l.endsWith("MF")).toList());
        System.out.println("   MANIFEST: " + run(List.of("unzip", "-p", "mr/mr.jar", "META-INF/MANIFEST.MF")).lines().filter(l -> l.startsWith("Multi") || l.startsWith("Main")).toList());
        for (String jdk : List.of(J21, J25))
            System.out.println("   java -jar mr.jar  (" + (jdk.equals(J21) ? "JDK 21" : "JDK 25") + ") → " + firstMeaningful(run(List.of(jdk + "/java", "-Dstdout.encoding=UTF-8", "-jar", "mr/mr.jar"))));
        System.out.println("   jar를 풀어 폴더로 실행 (JDK 25) → " + firstMeaningful(run(List.of(J25 + "/java", "-Dstdout.encoding=UTF-8", "-cp", "mr/c21", "app.Main"))));
        System.out.println("   JDK 25에서 -Djdk.util.jar.version=21 → " + firstMeaningful(run(List.of(J25 + "/java", "-Dstdout.encoding=UTF-8", "-Djdk.util.jar.version=21", "-jar", "mr/mr.jar"))));
        // 버전별 클래스의 공개 API가 다르면?
        write("mr/v25b/app/Text.java", "package app;\npublic class Text {\n    public static String describe() { return \"25\"; }\n    public static String extra() { return \"새 공개 메서드\"; }\n}\n");
        run(List.of(J25 + "/javac", "--release", "25", "-d", "mr/c25b", "mr/v25b/app/Text.java"));
        String bad = run(List.of(J25 + "/jar", "--create", "--file", "mr/bad.jar", "-C", "mr/c21", ".", "--release", "25", "-C", "mr/c25b", "."));
        System.out.println("   버전별 Text에 public 메서드를 더하면 jar 도구가:");
        bad.lines().limit(2).forEach(l -> System.out.println("     | " + l.strip()));
        System.out.println("     만들어졌나: " + Files.exists(W.resolve("mr/bad.jar")));
    }

    // ── ⑤ 바이너리 호환 vs 소스 호환 ──────────────────────
    static void binaryCompat() throws Exception {
        System.out.println("\n⑤ 라이브러리 v1 → v2 — 옛 플러그인(OldGreeter)은 v1으로 컴파일된 그대로");
        write("bc/v1/lib/Greeter.java", "package lib;\npublic interface Greeter { String hi(); }\n");
        write("bc/v1/lib/Counter.java", "package lib;\npublic class Counter { public static int count() { return 7; } }\n");
        write("bc/plugin/plug/OldGreeter.java", "package plug;\npublic class OldGreeter implements lib.Greeter { public String hi() { return \"hi\"; } }\n");
        write("bc/v2a/lib/Greeter.java", "package lib;\npublic interface Greeter { String hi(); String bye(); }\n");                       // 추상 메서드 추가
        write("bc/v2b/lib/Greeter.java", "package lib;\npublic interface Greeter { String hi(); default String bye() { return \"bye(기본)\"; } }\n");  // default 추가
        write("bc/v2/lib/Counter.java", "package lib;\npublic class Counter { public static long count() { return 7L; } }\n");               // 반환 타입 int → long
        write("bc/app/app/Main.java", """
                package app;
                public class Main {
                    public static void main(String[] a) {
                        lib.Greeter g = new plug.OldGreeter();
                        System.out.println(g.hi());
                        System.out.println(g.bye());
                    }
                }
                """);
        write("bc/app2/app/Count.java", "package app;\npublic class Count { public static void main(String[] a) { System.out.println(\"count \" + lib.Counter.count()); } }\n");
        javac("bc/l1", "bc/v1/lib/Greeter.java", "bc/v1/lib/Counter.java");
        javac("bc/p1", "-cp", "bc/l1", "bc/plugin/plug/OldGreeter.java");
        javac("bc/c1", "-cp", "bc/l1", "bc/app2/app/Count.java");                                     // v1으로 컴파일한 호출자
        for (String v : List.of("v2a", "v2b")) {
            javac("bc/l" + v, "bc/" + v + "/lib/Greeter.java");
            javac("bc/a" + v, "-cp", "bc/l" + v + File.pathSeparator + "bc/p1", "bc/app/app/Main.java");
            String out = run(List.of(J25 + "/java", "-Dstdout.encoding=UTF-8", "-cp", String.join(File.pathSeparator, "bc/l" + v, "bc/p1", "bc/a" + v), "app.Main"));
            System.out.println("   " + (v.equals("v2a") ? "v2 = 추상 bye() 추가" : "v2 = default bye() 추가") + ", 옛 플러그인 그대로 실행:");
            out.lines().filter(l -> !l.startsWith("\tat ")).limit(3).forEach(l -> System.out.println("     | " + l));
            String re = run(List.of(J25 + "/javac", "-cp", "bc/l" + v, "-d", "bc/re" + v, "bc/plugin/plug/OldGreeter.java"));
            System.out.println("     플러그인을 v2로 다시 컴파일: " + re.lines().filter(l -> l.contains("error")).findFirst().map(String::strip).orElse("성공"));
        }
        javac("bc/l2", "bc/v1/lib/Greeter.java", "bc/v2/lib/Counter.java");
        System.out.println("   Counter.count() 반환 타입 int → long, v1으로 컴파일한 호출자 그대로:");
        run(List.of(J25 + "/java", "-cp", "bc/l2" + File.pathSeparator + "bc/c1", "app.Count")).lines().filter(l -> !l.startsWith("\tat ")).limit(2)
                .forEach(l -> System.out.println("     | " + l));
        String rc = run(List.of(J25 + "/javac", "-cp", "bc/l2", "-d", "bc/c2", "bc/app2/app/Count.java"));
        System.out.println("     호출자를 v2로 다시 컴파일: " + (rc.lines().anyMatch(l -> l.contains("error")) ? "실패" : "성공") + " → 실행 "
                + firstMeaningful(run(List.of(J25 + "/java", "-cp", "bc/l2" + File.pathSeparator + "bc/c2", "app.Count"))));
    }

    // ── ⑥ jdeprscan ───────────────────────────────────────
    static void deprecation() throws Exception {
        System.out.println("\n⑥ jdeprscan — 폐기 예정 API를 쓰는 클래스 찾기");
        write("dep/Old.java", """
                public class Old {
                    public static void main(String[] a) throws Exception {
                        Integer i = new Integer(5);                         // 9 폐기, 16 제거 예정 → 25에서 제거 예정 해제
                        Runtime.getRuntime().runFinalization();             // 18 제거 예정
                        long id = Thread.currentThread().getId();           // 19 폐기 (제거 예정 아님)
                        System.out.println(i + id);
                    }
                }
                """);
        String w = run(List.of(J25 + "/javac", "--release", "21", "-d", "dep/out", "dep/Old.java"));
        System.out.println("   javac 경고: " + w.lines().filter(l -> l.contains("warning")).map(l -> l.replaceAll(".*warning: ", "")).toList());
        for (List<String> opt : List.of(List.of("--release", "25", "--for-removal"), List.of("--release", "21", "--for-removal"), List.of("--release", "25"))) {
            List<String> cmd = new ArrayList<>(List.of(J25 + "/jdeprscan"));
            cmd.addAll(opt);
            cmd.add("dep/out");
            System.out.println("   jdeprscan " + String.join(" ", opt) + ":");
            run(cmd).lines().filter(l -> !l.isBlank()).forEach(l -> System.out.println("     | " + l));
        }
    }

    // ── ⑦ 미리보기 기능 ────────────────────────────────────
    static void preview() throws Exception {
        System.out.println("\n⑦ 미리보기(preview) 기능 — JDK 25의 기본형 패턴(JEP 507)");
        write("pv/P.java", """
                public class P {
                    public static void main(String[] a) {
                        Object o = 42;
                        System.out.println(switch (o) { case int i when i > 40 -> "큰 int " + i; case int i -> "int " + i; default -> "기타"; });
                    }
                }
                """);
        String plain = run(List.of(J25 + "/javac", "--release", "25", "-d", "pv/x", "pv/P.java"));
        System.out.println("   --enable-preview 없이 컴파일: " + plain.lines().filter(l -> l.contains("error")).findFirst().map(l -> l.replaceAll("^.*error: ", "")).orElse("성공"));
        run(List.of(J25 + "/javac", "--release", "25", "--enable-preview", "-d", "pv/out", "pv/P.java"));
        byte[] b = Files.readAllBytes(W.resolve("pv/out/P.class"));
        System.out.printf("   --enable-preview로 컴파일 → major %d, minor %d (0x%04X)%n", major(W.resolve("pv/out/P.class")), ((b[4] & 0xff) << 8) | (b[5] & 0xff), ((b[4] & 0xff) << 8) | (b[5] & 0xff));
        System.out.println("   JDK 25, 플래그 없이 → " + firstMeaningful(run(List.of(J25 + "/java", "-cp", "pv/out", "P"))));
        System.out.println("   JDK 25, --enable-preview → " + firstMeaningful(run(List.of(J25 + "/java", "-Dstdout.encoding=UTF-8", "--enable-preview", "-cp", "pv/out", "P"))));
        System.out.println("   JDK 21, --enable-preview → " + firstMeaningful(run(List.of(J21 + "/java", "--enable-preview", "-cp", "pv/out", "P"))));
    }

    // ── 도우미 ─────────────────────────────────────────────
    static int major(Path cls) throws IOException {
        if (!Files.exists(cls)) return -1;
        byte[] b = Files.readAllBytes(cls);
        return ((b[6] & 0xff) << 8) | (b[7] & 0xff);
    }
    static void javac(String out, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(J25 + "/javac", "-d", out));
        cmd.addAll(List.of(args));
        String r = run(cmd);
        if (r.contains("error")) throw new IllegalStateException(r);
    }
    static String firstMeaningful(String out) {
        return out.lines().filter(l -> !l.isBlank() && !l.startsWith("\tat ") && !l.startsWith("Error: LinkageError")).findFirst().orElse("").strip();
    }
    static String run(List<String> cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(W.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.lines().filter(l -> !l.startsWith("Picked up")).collect(Collectors.joining("\n"));
    }
    static void write(String rel, String c) throws IOException { Path p = W.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p, c); }
    static void clean(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        Files.createDirectories(d);
    }
}
