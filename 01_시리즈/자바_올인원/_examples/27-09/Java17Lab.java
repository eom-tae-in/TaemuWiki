import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InvalidClassException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.PrintWriter;
import java.io.Serializable;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;
import java.util.spi.ToolProvider;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 27-09 Java 17 — ① javac --release 16·17(+경고), ② sealed를 JVM이 실행 중에도 지키는지(따로 컴파일한 침입 클래스),
 * ③ 강한 캡슐화 완성(--add-exports·--add-opens, jdk.unsupported의 Unsafe와 JDK 24+ 경고), ④ RandomGenerator 알고리즘 목록과
 * 스레드 2개의 처리량(값은 출력하지 않아요), ⑤ Security Manager: JDK 21 vs 25, ⑥ 역직렬화 필터 팩터리(JEP 415, 방어 기능),
 * ⑦ 17에서 사라진 것들. 파일은 work/에만 두고 지워요.
 */
public class Java17Lab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();
    static final String J21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/java";

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            probe();
            sealedAtRuntime();
            encapsulation();
            randoms();
            securityManager();
            deserialFilter();
            removed();
        } finally {
            clean();
        }
    }

    // ---------- ① --release 16 · 17 ----------

    static final Map<String, String> SNIPPETS = new LinkedHashMap<>();
    static {
        SNIPPETS.put("sealed interface … permits", "sealed interface A permits B { } final class B implements A { }");
        SNIPPETS.put("RandomGenerator.of(\"L64X128MixRandom\")", "class A { Object f() { return java.util.random.RandomGenerator.of(\"L64X128MixRandom\"); } }");
        SNIPPETS.put("HexFormat.of()", "class A { Object f() { return java.util.HexFormat.of(); } }");
        SNIPPETS.put("InstantSource.system()", "class A { Object f() { return java.time.InstantSource.system(); } }");
        SNIPPETS.put("Map.Entry.copyOf(e)", "class A { Object f(java.util.Map.Entry<String, Integer> e) { return java.util.Map.Entry.copyOf(e); } }");
        SNIPPETS.put("process.inputReader()", "class A { Object f(Process p) { return p.inputReader(); } }");
        SNIPPETS.put("strictfp 메서드", "class A { strictfp double f(double x) { return x * 2; } }");
        SNIPPETS.put("class X extends java.applet.Applet", "class A extends java.applet.Applet { }");
        SNIPPETS.put("new SecurityManager()", "class A { Object f() { return new SecurityManager(); } }");
        SNIPPETS.put("switch (o) { case String s -> … }", "class A { int f(Object o) { return switch (o) { case String s -> s.length(); default -> 0; }; } }");
    }

    static int seq;

    static String javac(String src, String rel) throws IOException {
        Path dir = W.resolve("p" + (seq++));
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("A.java"), src);
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err),
                "--release", rel, "-Xlint:all,-options,-serial", "-d", dir.toString(), dir.resolve("A.java").toString());
        if (rc != 0) return "X";
        List<String> cats = err.toString().lines().filter(l -> l.contains("warning: [")).map(l -> l.replaceAll(".*warning: \\[(\\w+)\\].*", "$1")).distinct().toList();
        return cats.isEmpty() ? "O" : "O(경고 " + String.join(",", cats) + ")";
    }

    static void probe() throws IOException {
        System.out.println("① javac --release 16 · 17 (-Xlint:all) — 컴파일되나, 경고는 무엇인가");
        for (var e : SNIPPETS.entrySet()) {
            System.out.printf("  %-40s 16:%-20s 17:%s%n", e.getKey(), javac(e.getValue(), "16"), javac(e.getValue(), "17"));
        }
        System.out.println();
    }

    // ---------- 자식 프로세스 ----------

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

    // ---------- ② sealed ----------

    static void sealedAtRuntime() throws Exception {
        System.out.println("② sealed(15·16 미리보기 → 17 정식, JEP 409) — 컴파일러만이 아니라 JVM도 지켜요");
        Path real = W.resolve("sealed/real");
        Path stub = W.resolve("sealed/stub");
        Files.createDirectories(real);
        Files.createDirectories(stub);
        Files.writeString(real.resolve("Shape.java"), "public sealed interface Shape permits Circle, Square { }");
        Files.writeString(real.resolve("Circle.java"), "public record Circle(double r) implements Shape { }");
        Files.writeString(real.resolve("Square.java"), "public record Square(double side) implements Shape { }");
        Files.writeString(real.resolve("Main.java"), """
                public class Main {
                    public static void main(String[] a) throws Exception {
                        System.out.print("isSealed=" + Shape.class.isSealed() + " permitted=" + Shape.class.getPermittedSubclasses().length + " → ");
                        try {
                            Object t = Class.forName("Tri").getDeclaredConstructor().newInstance();
                            System.out.print("Tri 로딩 성공: " + (t instanceof Shape));
                        } catch (Throwable e) {
                            System.out.print(e.getClass().getSimpleName() + ": " + e.getMessage());
                        }
                    }
                }
                """);
        compile(real, real.resolve("Shape.java").toString(), real.resolve("Circle.java").toString(), real.resolve("Square.java").toString(), real.resolve("Main.java").toString());
        Path tri = W.resolve("sealed/Tri.java");
        Files.writeString(tri, "public class Tri implements Shape { }");
        System.out.println("  같이 컴파일하면 → " + compile(W.resolve("sealed/x"), "-cp", real.toString(), tri.toString()).replace(tri.toString(), "Tri.java"));
        Files.writeString(stub.resolve("Shape.java"), "public interface Shape { }");
        compile(stub, stub.resolve("Shape.java").toString());
        compile(real, "-cp", stub.toString(), tri.toString());
        System.out.println("  가짜(봉인 안 된) Shape로 Tri만 따로 컴파일해 끼워 넣고 실행하면 → " + run(JAVA, "-Dstdout.encoding=UTF-8", "-cp", real.toString(), "Main").text());
        System.out.println();
    }

    // ---------- ③ 강한 캡슐화 ----------

    static void encapsulation() throws Exception {
        System.out.println("③ 강한 캡슐화 완성(17, JEP 403) — 내부 API를 쓰는 세 가지 길");
        System.out.println("  JDK 25 --illegal-access=permit → " + run(JAVA, "--illegal-access=permit", "-version").text().lines().findFirst().orElse(""));
        Path d = W.resolve("enc");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Peek.java"), """
                public class Peek {
                    public static void main(String[] a) {
                        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocateDirect(64);
                        System.out.print("DirectBuffer 주소 얻음: " + (((sun.nio.ch.DirectBuffer) b).address() != 0));
                    }
                }
                """);
        String plain = compile(d.resolve("o1"), d.resolve("Peek.java").toString());
        System.out.println("  javac(옵션 없음) → " + plain.replace(d.resolve("Peek.java").toString(), "Peek.java"));
        String withExp = compile(d.resolve("o2"), "--add-exports", "java.base/sun.nio.ch=ALL-UNNAMED", d.resolve("Peek.java").toString());
        System.out.println("  javac --add-exports java.base/sun.nio.ch=ALL-UNNAMED → " + (withExp.isEmpty() ? "컴파일 성공" : withExp));
        System.out.println("    실행(옵션 없음) → " + run(JAVA, "-cp", d.resolve("o2").toString(), "Peek").text().lines().findFirst().orElse(""));
        System.out.println("    실행 --add-exports … → " + run(JAVA, "-Dstdout.encoding=UTF-8", "--add-exports", "java.base/sun.nio.ch=ALL-UNNAMED", "-cp", d.resolve("o2").toString(), "Peek").text());
        Files.writeString(d.resolve("U.java"), """
                public class U {
                    public static void main(String[] a) throws Exception {
                        var f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
                        f.setAccessible(true);
                        sun.misc.Unsafe u = (sun.misc.Unsafe) f.get(null);
                        long m = u.allocateMemory(16);
                        u.putLong(m, 42L);
                        System.out.println("read=" + u.getLong(m));
                        u.freeMemory(m);
                    }
                }
                """);
        compile(d.resolve("o3"), "--release", "21", d.resolve("U.java").toString());
        for (String[] jvm : new String[][] {{"JDK 21", J21}, {"JDK 25", JAVA}}) {
            if (!Files.exists(Path.of(jvm[1]))) continue;
            Out o = run(jvm[1], "-cp", d.resolve("o3").toString(), "U");
            List<String> ls = o.text().lines().toList();
            long warn = ls.stream().filter(l -> l.startsWith("WARNING")).count();
            String read = ls.stream().filter(l -> l.startsWith("read=")).findFirst().orElse("?");
            System.out.println("  sun.misc.Unsafe(jdk.unsupported, 여전히 열림)로 메모리 쓰기 · " + jvm[0] + " → " + read + ", WARNING 줄 " + warn + "개"
                    + (warn > 0 ? " (\"" + ls.stream().filter(l -> l.startsWith("WARNING")).findFirst().orElse("") + "\")" : ""));
        }
        System.out.println();
    }

    // ---------- ④ RandomGenerator ----------

    static void randoms() throws Exception {
        System.out.println("④ RandomGenerator(17, JEP 356) — 하나의 인터페이스, 여러 알고리즘 (값은 출력하지 않아요)");
        Map<String, List<String>> groups = new TreeMap<>();
        RandomGeneratorFactory.all().forEach(f -> groups.computeIfAbsent(f.group(), k -> new ArrayList<>())
                .add(f.name() + "(" + f.stateBits() + "bit" + (f.isJumpable() ? ",jump" : "") + (f.isSplittable() ? ",split" : "") + ")"));
        groups.forEach((g, l) -> System.out.println("  " + g + ": " + l.stream().sorted().toList()));
        System.out.println("  RandomGenerator.getDefault() → " + RandomGenerator.getDefault().getClass().getSimpleName()
                + " | Random도 RandomGenerator? " + (new Random() instanceof RandomGenerator) + " | SecureRandom도? " + (new java.security.SecureRandom() instanceof RandomGenerator));

        int perThread = 5_000_000;
        Map<String, List<Double>> res = new LinkedHashMap<>();
        for (int round = 0; round < 3; round++) {
            Random shared = new Random();
            res.computeIfAbsent("Random 하나를 두 스레드가 공유", k -> new ArrayList<>()).add(bench(perThread, () -> shared));
            res.computeIfAbsent("ThreadLocalRandom.current()", k -> new ArrayList<>()).add(bench(perThread, ThreadLocalRandom::current));
            res.computeIfAbsent("스레드마다 L64X128MixRandom", k -> new ArrayList<>()).add(benchOwn(perThread));
        }
        res.forEach((k, v) -> System.out.printf("  스레드 2개 × nextLong %d번 · %-28s %.1f~%.1fns/개%n", perThread, k,
                v.stream().min(Double::compare).orElseThrow(), v.stream().max(Double::compare).orElseThrow()));
        System.out.println();
    }

    static volatile long sink;

    static double bench(int n, java.util.function.Supplier<RandomGenerator> src) throws InterruptedException {
        Thread[] ts = new Thread[2];
        long t = System.nanoTime();
        for (int i = 0; i < 2; i++) {
            ts[i] = new Thread(() -> {
                RandomGenerator g = src.get();
                long acc = 0;
                for (int k = 0; k < n; k++) acc += g.nextLong();
                sink += acc;
            });
            ts[i].start();
        }
        for (Thread th : ts) th.join();
        return (System.nanoTime() - t) / (double) (2L * n);
    }

    static double benchOwn(int n) throws InterruptedException {
        return bench(n, () -> RandomGenerator.of("L64X128MixRandom"));
    }

    // ---------- ⑤ Security Manager ----------

    static void securityManager() throws Exception {
        System.out.println("⑤ Security Manager: 17 '제거 예정'(JEP 411) → 24 켤 수 없음(JEP 486)");
        Path d = W.resolve("sm");
        Files.createDirectories(d);
        Files.writeString(d.resolve("SM.java"), """
                public class SM {
                    public static void main(String[] a) {
                        try {
                            System.setSecurityManager(new SecurityManager());
                            System.out.println("설치됨=" + (System.getSecurityManager() != null));
                        } catch (Throwable t) {
                            System.out.println(t.getClass().getSimpleName() + ": " + t.getMessage());
                        }
                    }
                }
                """);
        compile(d, "--release", "17", d.resolve("SM.java").toString());
        for (String[] jvm : new String[][] {{"JDK 21", J21}, {"JDK 25", JAVA}}) {
            if (!Files.exists(Path.of(jvm[1]))) continue;
            for (String[] mode : new String[][] {{"옵션 없음"}, {"-Djava.security.manager=allow", "-Djava.security.manager=allow"}, {"-Djava.security.manager", "-Djava.security.manager"}}) {
                List<String> cmd = new ArrayList<>(List.of(jvm[1], "-Dstdout.encoding=UTF-8"));
                if (mode.length > 1) cmd.add(mode[1]);
                cmd.addAll(List.of("-cp", d.toString(), "SM"));
                Out o = run(cmd);
                List<String> ls = o.text().lines().toList();
                long warn = ls.stream().filter(l -> l.startsWith("WARNING")).count();
                String last = ls.stream().filter(l -> !l.startsWith("WARNING") && !l.startsWith("\tat ")).reduce((x, y) -> y).orElse("");
                if (ls.stream().anyMatch(l -> l.startsWith("Error occurred during initialization"))) last = "JVM 시작 실패: " + ls.get(1);
                System.out.println("  " + jvm[0] + " " + mode[0] + " → " + last + (warn > 0 ? " (WARNING " + warn + "줄)" : ""));
            }
        }
        System.out.println();
    }

    // ---------- ⑥ 역직렬화 필터 ----------

    record Pt(int x, int y) implements Serializable { }

    static class Unexpected implements Serializable {
        int v = 1;
        @Override public String toString() { return "Unexpected(v=" + v + ")"; }
    }

    static void deserialFilter() throws Exception {
        System.out.println("⑥ 역직렬화 필터 팩터리(17, JEP 415) — 허용 목록 밖의 클래스는 읽기 전에 거절(방어 기능)");
        String pattern = "java.base/*;" + Pt.class.getName() + ";maxdepth=5;!*";
        ObjectInputFilter allow = ObjectInputFilter.Config.createFilter(pattern);
        List<String> seen = new ArrayList<>();
        ObjectInputFilter logging = info -> {
            if (info.serialClass() != null) seen.add(info.serialClass().getSimpleName());
            return ObjectInputFilter.Status.UNDECIDED;
        };
        // 팩터리는 스트림을 만들 때마다 불려 그 스트림의 필터를 정해요. 첫 스트림이 만들어지기 전에 한 번만 설치할 수 있어요.
        ObjectInputFilter.Config.setSerialFilterFactory((current, requested) -> ObjectInputFilter.merge(requested != null ? requested : allow, logging));
        byte[] okBytes = ser(new ArrayList<>(List.of(new Pt(1, 2), new Pt(3, 4))));
        byte[] badBytes = ser(new ArrayList<>(List.of(new Pt(1, 2), new Unexpected())));
        System.out.println("  JVM 전체 팩터리 = (스트림이 고른 필터 또는 기본 허용 목록 \"" + pattern + "\") + 검사 기록");
        System.out.println("    Pt 두 개 리스트, 스트림 필터 없음 → " + deser(okBytes, null) + ", 검사한 클래스 " + seen);
        seen.clear();
        System.out.println("    Pt + Unexpected 리스트, 스트림 필터 없음 → " + deser(badBytes, null) + ", 검사한 클래스 " + seen);
        seen.clear();
        ObjectInputFilter wider = ObjectInputFilter.Config.createFilter(pattern.replace(";!*", ";" + Unexpected.class.getName() + ";!*"));
        System.out.println("    같은 바이트, 이 스트림만 Unexpected도 허용하는 필터 → " + deser(badBytes, wider) + ", 검사한 클래스 " + seen);
        try {
            ObjectInputFilter.Config.setSerialFilterFactory((c, r) -> r);
            System.out.println("    팩터리 다시 설치 → 성공");
        } catch (IllegalStateException e) {
            System.out.println("    팩터리 다시 설치 → IllegalStateException(한 번만 설치 가능)");
        }
        System.out.println();
    }

    static byte[] ser(Object o) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(bos)) { oos.writeObject(o); }
        return bos.toByteArray();
    }

    static String deser(byte[] b, ObjectInputFilter f) {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(b))) {
            if (f != null) in.setObjectInputFilter(f);
            return "읽음 " + in.readObject();
        } catch (InvalidClassException e) {
            return "InvalidClassException(" + e.getMessage() + ")";
        } catch (Exception e) {
            return e.getClass().getSimpleName();
        }
    }

    // ---------- ⑦ 17에서 사라진 것들 ----------

    static void removed() throws Exception {
        System.out.println("⑦ 17에서 사라진 것들");
        List<String> r = new ArrayList<>();
        for (String c : List.of("java.rmi.activation.Activatable", "java.applet.Applet", "java.lang.SecurityManager")) {
            try { Class.forName(c); r.add(c + " 있음"); } catch (ClassNotFoundException e) { r.add(c + " 없음"); }
        }
        System.out.println("  " + r);
        Path home = Path.of(JAVA).getParent();
        System.out.println("  bin/jaotc 있음? " + Files.exists(home.resolve("jaotc")) + " | JDK 25 -XX:+UseAOT → "
                + run(JAVA, "-XX:+UseAOT", "-version").text().lines().findFirst().orElse(""));
        if (Files.exists(Path.of(J21))) System.out.println("  JDK 21 -XX:+UseAOT → " + run(J21, "-XX:+UseAOT", "-version").text().lines().findFirst().orElse(""));
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
