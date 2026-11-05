import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.RecordComponent;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.spi.ToolProvider;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 27-08 Java 12~16 — ① javac --release 11~17로 언어 기능·API가 정식이 된 버전, ② Helpful NPE(14 → 15 기본),
 * ③ 따로 컴파일한 enum에 상수가 늘었을 때 switch 식(14로 컴파일 → ICCE, 21로 컴파일 → MatchException)과 옛 switch 문,
 * ④ 텍스트 블록의 들여쓰기·\s·\, ⑤ record의 정체, ⑥ 사라진 JVM 옵션(CMS·편향 락·ParallelOld)과 Shenandoah,
 * ⑦ 값 기반 클래스 경고(JDK 21 javac vs 25), ⑧ 유닉스 도메인 소켓(16). 파일은 work/에만 두고 지워요.
 */
public class Java12_16Lab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();
    static final String J21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/java";
    static final String JAVAC21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/javac";

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            probe();
            helpfulNpe();
            enumSwitch();
            textBlocks();
            records();
            removedOptions();
            valueBased();
            unixSockets();
        } finally {
            clean();
        }
    }

    // ---------- ① --release 11 ~ 17 ----------

    static final Map<String, String> SNIPPETS = new LinkedHashMap<>();
    static {
        SNIPPETS.put("switch 화살표 식 (k) { case 1 -> 2; }", "class A { int f(int k) { return switch (k) { case 1 -> 2; default -> 0; }; } }");
        SNIPPETS.put("switch 식 블록의 yield", "class A { int f(int k) { return switch (k) { case 1: yield 2; default: yield 0; }; } }");
        SNIPPETS.put("텍스트 블록 \"\"\"", "class A { String s = \"\"\"\n    hi\n    \"\"\"; }");
        SNIPPETS.put("record P(int x) { }", "record A(int x) { }");
        SNIPPETS.put("o instanceof String s", "class A { int f(Object o) { return o instanceof String s ? s.length() : 0; } }");
        SNIPPETS.put("sealed interface … permits", "sealed interface A permits B { } final class B implements A { }");
        SNIPPETS.put("\"x\".indent(2) (12)", "class A { String f() { return \"x\".indent(2); } }");
        SNIPPETS.put("Collectors.teeing (12)", "class A { Object f() { return java.util.stream.Stream.of(1).collect(java.util.stream.Collectors.teeing(java.util.stream.Collectors.counting(), java.util.stream.Collectors.counting(), (a, b) -> a + b)); } }");
        SNIPPETS.put("Files.mismatch (12)", "class A { long f(java.nio.file.Path a, java.nio.file.Path b) throws Exception { return java.nio.file.Files.mismatch(a, b); } }");
        SNIPPETS.put("@java.io.Serial (14)", "class A implements java.io.Serializable { @java.io.Serial private static final long serialVersionUID = 1L; }");
        SNIPPETS.put("\"%d\".formatted(1) (15)", "class A { String f() { return \"%d\".formatted(1); } }");
        SNIPPETS.put("Class.isHidden() (15)", "class A { boolean f() { return A.class.isHidden(); } }");
        SNIPPETS.put("Stream.toList() (16)", "class A { Object f() { return java.util.stream.Stream.of(1).toList(); } }");
        SNIPPETS.put("Stream.mapMulti (16)", "class A { Object f() { return java.util.stream.Stream.of(1).<Integer>mapMulti((x, sink) -> sink.accept(x)).count(); } }");
        SNIPPETS.put("UnixDomainSocketAddress (16)", "class A { Object f() { return java.net.UnixDomainSocketAddress.of(\"s\"); } }");
    }

    static int seq;

    static String javac(String src, String... opts) throws IOException {
        Path dir = W.resolve("p" + (seq++));
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("A.java"), src);
        List<String> a = new ArrayList<>(List.of(opts));
        a.addAll(List.of("-Xlint:-options", "-d", dir.toString(), dir.resolve("A.java").toString()));
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), a.toArray(String[]::new));
        return rc == 0 ? (err.toString().contains("[removal]") ? "O*" : "O") : "X";
    }

    static void probe() throws IOException {
        System.out.println("① javac --release 11 ~ 17 — 정식으로 컴파일되나(O/X, O*는 '제거 예정' 경고와 함께 컴파일, 미리보기 기간은 지금의 javac에선 X)");
        System.out.printf("  %-36s %s%n", "", "11  12  13  14  15  16  17");
        for (var e : SNIPPETS.entrySet()) {
            StringBuilder row = new StringBuilder();
            for (int rel = 11; rel <= 17; rel++) row.append(String.format("%-4s", javac(e.getValue(), "--release", String.valueOf(rel))));
            System.out.printf("  %-36s %s%n", e.getKey(), row.toString().strip());
        }
        System.out.println();
    }

    // ---------- 자식 ----------

    record Out(String text, int rc) { }

    static Out run(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Out(out.strip(), p.waitFor());
    }

    static Out run(String... cmd) throws Exception { return run(List.of(cmd)); }

    // ---------- ② Helpful NPE ----------

    static void helpfulNpe() throws Exception {
        System.out.println("② Helpful NullPointerException(14, JEP 358 · 15부터 기본으로 켜짐)");
        Path d = W.resolve("npe");
        Files.createDirectories(d);
        Files.writeString(d.resolve("N.java"), """
                public class N {
                    static class Address { String city; }
                    static class Customer { Address address; }
                    static class Order { Customer customer = new Customer(); }
                    public static void main(String[] a) {
                        try {
                            if (a[0].equals("chain")) { Order order = new Order(); System.out.print(order.customer.address.city.length()); }
                            else { int[][] grid = new int[2][]; grid[1][0] = 3; }
                        } catch (NullPointerException e) { System.out.print(e.getMessage()); }
                    }
                }
                """);
        compile(d.resolve("g"), "-g", d.resolve("N.java").toString());
        compile(d.resolve("ng"), "-g:none", d.resolve("N.java").toString());
        for (String mode : List.of("chain", "grid")) {
            String code = mode.equals("chain") ? "order.customer.address.city.length()" : "grid[1][0] = 3";
            System.out.println("  " + code);
            System.out.println("    javac -g(지역 변수 이름 포함) → " + run(JAVA, "-cp", d.resolve("g").toString(), "N", mode).text());
            System.out.println("    javac -g:none(이름 없음)      → " + run(JAVA, "-cp", d.resolve("ng").toString(), "N", mode).text());
            System.out.println("    -XX:-ShowCodeDetailsInExceptionMessages → " + run(JAVA, "-XX:-ShowCodeDetailsInExceptionMessages", "-cp", d.resolve("g").toString(), "N", mode).text());
        }
        System.out.println();
    }

    // ---------- ③ enum switch ----------

    static void enumSwitch() throws Exception {
        System.out.println("③ switch 식은 빠짐없음을 검사해요 — Color{RED, GREEN}으로 컴파일한 Use를, BLUE를 더한 Color와 함께 실행하면");
        String use = """
                public class Use {
                    static int expr(Color c) { return switch (c) { case RED -> 1; case GREEN -> 2; }; }
                    static int stmt(Color c) { int r = -1; switch (c) { case RED: r = 1; break; case GREEN: r = 2; break; } return r; }
                    public static void main(String[] a) {
                        Color c = Color.valueOf(a[0]);
                        String s;
                        try { s = "switch 식 " + expr(c); } catch (Throwable t) { s = "switch 식 " + t.getClass().getSimpleName(); }
                        System.out.print(s + " | 옛 switch 문 " + stmt(c));
                    }
                }
                """;
        for (String rel : List.of("14", "17", "21")) {
            Path d = W.resolve("enum" + rel);
            Files.createDirectories(d);
            Files.writeString(d.resolve("Color.java"), "public enum Color { RED, GREEN }");
            Files.writeString(d.resolve("Use.java"), use);
            compile(d, "--release", rel, d.resolve("Color.java").toString(), d.resolve("Use.java").toString());
            Files.writeString(d.resolve("Color.java"), "public enum Color { RED, GREEN, BLUE }");
            compile(d, "--release", rel, d.resolve("Color.java").toString());
            String red = run(JAVA, "-Dstdout.encoding=UTF-8", "-cp", d.toString(), "Use", "RED").text();
            String blue = run(JAVA, "-Dstdout.encoding=UTF-8", "-cp", d.toString(), "Use", "BLUE").text();
            long extra;
            try (Stream<Path> s = Files.list(d)) { extra = s.filter(p -> p.getFileName().toString().startsWith("Use$")).count(); }
            System.out.println("  --release " + rel + "로 컴파일(Use$ 보조 클래스 " + extra + "개): RED → " + red + " / BLUE → " + blue);
        }
        System.out.println();
    }

    static void compile(Path out, String... args) {
        List<String> a = new ArrayList<>(List.of("-Xlint:-options", "-d", out.toString()));
        a.addAll(List.of(args));
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), a.toArray(String[]::new));
        if (rc != 0) System.out.println("    (컴파일 실패) " + err.toString().lines().findFirst().orElse(""));
    }

    // ---------- ④ 텍스트 블록 ----------

    static String show(String s) {
        return s.replace(" ", "·").replace("\n", "⏎");
    }

    static void textBlocks() {
        System.out.println("④ 텍스트 블록(13·14 미리보기 → 15 정식, JEP 378) — 공백을 ·, 줄바꿈을 ⏎로 보여요");
        String a = """
                {
                  "id": 1,
                  "name": "kim"
                }
                """;
        String b = """
                {
                  "id": 1,
                  "name": "kim"
                }""";
        String c = """
                {
                  "id": 1,
                  "name": "kim"
                }
            """;
        String d = """
                trailing
                kept\s
                one \
                line
                """;
        System.out.println("  닫는 \"\"\"를 내용과 같은 줄 높이에 → " + show(a));
        System.out.println("  닫는 \"\"\"를 마지막 줄 끝에     → " + show(b));
        System.out.println("  닫는 \"\"\"를 4칸 왼쪽에        → " + show(c));
        System.out.println("  끝 공백 3칸 / \\s / 줄 끝 \\     → " + show(d));
        String lit = "{\n  \"id\": 1,\n  \"name\": \"kim\"\n}\n";
        System.out.println("  텍스트 블록 a == 같은 내용의 일반 문자열 리터럴? " + (a == lit) + " (둘 다 컴파일 시점 상수라 같은 객체)");
        System.out.println("  \"a\\\\tb\".translateEscapes() 길이 " + "a\\tb".translateEscapes().length() + ", \"  x\\n   y\".stripIndent() → " + show("  x\n   y".stripIndent()));
        System.out.println();
    }

    // ---------- ⑤ record ----------

    record Point(int x, int y) {
        Point {
            if (x < 0 || y < 0) throw new IllegalArgumentException("음수 좌표 " + x + "," + y);
        }
        Point scale(int k) { return new Point(x * k, y * k); }
    }

    static void records() throws Exception {
        System.out.println("⑤ record(14·15 미리보기 → 16 정식, JEP 395)");
        Point p = new Point(1, 2);
        RecordComponent[] rc = Point.class.getRecordComponents();
        List<String> comps = new ArrayList<>();
        for (RecordComponent c : rc) comps.add(c.getType() + " " + c.getName() + " → 접근자 " + c.getAccessor().getName() + "()");
        String bad;
        try { new Point(-1, 2); bad = "생성됨"; } catch (IllegalArgumentException e) { bad = "IAE(" + e.getMessage() + ")"; }
        System.out.println("  " + p + ", equals " + p.equals(new Point(1, 2)) + ", scale(3) " + p.scale(3) + ", 부모 " + Point.class.getSuperclass().getSimpleName()
                + ", final? " + java.lang.reflect.Modifier.isFinal(Point.class.getModifiers()) + ", new Point(-1, 2) → " + bad);
        System.out.println("  구성 요소 " + comps);
        Path d = W.resolve("rec");
        Files.createDirectories(d);
        Files.writeString(d.resolve("R.java"), "public record R(int x, String name) { }");
        compile(d, d.resolve("R.java").toString());
        StringWriter jp = new StringWriter();
        ToolProvider.findFirst("javap").orElseThrow().run(new PrintWriter(jp), new PrintWriter(new StringWriter()), "-c", "-p", d.resolve("R.class").toString());
        List<String> indy = jp.toString().lines().filter(l -> l.contains("invokedynamic")).map(l -> l.replaceAll(".*InvokeDynamic #\\d+:", "").strip()).toList();
        System.out.println("  javap: toString·hashCode·equals 본문이 invokedynamic " + indy.size() + "개 " + indy + " (부트스트랩 ObjectMethods)");
        System.out.println();
    }

    // ---------- ⑥ 사라진 JVM 옵션 ----------

    static void removedOptions() throws Exception {
        System.out.println("⑥ 12~16에 사라진 JVM 옵션이 옛 시동 스크립트에 남아 있으면");
        String[][] opts = {
                {"-XX:+UseConcMarkSweepGC", "CMS: 9 예고 → 14 제거(JEP 363)"},
                {"-XX:+UseParallelOldGC", "Parallel Scavenge + Serial Old 조합 정리: 14 예고 → 15 옵션 무시(JEP 366)"},
                {"-XX:+UseBiasedLocking", "편향 락: 15 예고(JEP 374) → 18 옵션 무시"},
        };
        for (String[] o : opts) {
            System.out.println("  " + o[0] + " — " + o[1]);
            if (Files.exists(Path.of(J21))) {
                Out r = run(J21, o[0], "-version");
                System.out.println("    JDK 21 → 종료 코드 " + r.rc() + ": " + r.text().lines().findFirst().orElse(""));
            }
            Out r = run(JAVA, o[0], "-version");
            System.out.println("    JDK 25 → 종료 코드 " + r.rc() + ": " + r.text().lines().findFirst().orElse(""));
        }
        Out ign = run(JAVA, "-XX:+IgnoreUnrecognizedVMOptions", "-XX:+UseConcMarkSweepGC", "-XX:+PrintCommandLineFlags", "-version");
        String gc = Arrays.stream(ign.text().split("\\s+")).filter(s -> s.startsWith("-XX:+Use") && s.endsWith("GC")).findFirst().orElse("?");
        System.out.println("  JDK 25 + -XX:+IgnoreUnrecognizedVMOptions → 종료 코드 " + ign.rc() + ", 실제로 고른 GC " + gc);
        Path g = W.resolve("gcn");
        Files.createDirectories(g);
        Files.writeString(g.resolve("GcNames.java"), """
                public class GcNames {
                    public static void main(String[] a) {
                        var n = new java.util.ArrayList<String>();
                        for (var b : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) n.add(b.getName());
                        System.out.print(n);
                    }
                }
                """);
        System.out.println("  Shenandoah(12 실험 → 15 정식, JEP 379) -XX:+UseShenandoahGC → " + run(JAVA, "-XX:+UseShenandoahGC", g.resolve("GcNames.java").toString()).text());
        System.out.println();
    }

    // ---------- ⑦ 값 기반 클래스 ----------

    static void valueBased() throws Exception {
        System.out.println("⑦ 값 기반 클래스 경고(16, JEP 390) — synchronized (Integer.valueOf(1)) 와 new Integer(5)");
        Path d = W.resolve("vb");
        Files.createDirectories(d);
        Files.writeString(d.resolve("V.java"), """
                public class V {
                    public static void main(String[] a) {
                        Integer k = Integer.valueOf(1);
                        synchronized (k) { System.out.print("in "); }
                        Integer n = new Integer(5);
                        System.out.print(n);
                    }
                }
                """);
        if (Files.exists(Path.of(JAVAC21))) {
            Out r = run(JAVAC21, "-Xlint:all", "-d", d.resolve("o21").toString(), d.resolve("V.java").toString());
            System.out.println("  JDK 21 javac → " + r.text().lines().filter(l -> l.contains("warning:")).map(l -> l.substring(l.indexOf("warning:"))).toList());
        }
        StringWriter err = new StringWriter();
        ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), "-Xlint:all", "-d", d.resolve("o25").toString(), d.resolve("V.java").toString());
        System.out.println("  JDK 25 javac → " + err.toString().lines().filter(l -> l.contains("warning:")).map(l -> l.substring(l.indexOf("warning:"))).toList());
        Out r = run(JAVA, "-XX:+UnlockDiagnosticVMOptions", "-XX:DiagnoseSyncOnValueBasedClasses=2", "-cp", d.resolve("o25").toString(), "V");
        System.out.println("  실행 + -XX:DiagnoseSyncOnValueBasedClasses=2 → " + r.text().lines().map(String::strip).filter(l -> !l.isEmpty()).limit(2).toList());
        System.out.println();
    }

    // ---------- ⑧ 유닉스 도메인 소켓 ----------

    static void unixSockets() throws Exception {
        System.out.println("⑧ 유닉스 도메인 소켓(16, JEP 380) — 같은 컴퓨터 안에서 파일 경로로 연결");
        Path sock = W.resolve("lab.sock");
        UnixDomainSocketAddress addr = UnixDomainSocketAddress.of(sock);
        try (ServerSocketChannel server = ServerSocketChannel.open(StandardProtocolFamily.UNIX)) {
            server.bind(addr);
            boolean fileThere = Files.exists(sock);
            Thread t = new Thread(() -> {
                try (SocketChannel ch = server.accept()) {
                    ByteBuffer buf = ByteBuffer.allocate(64);
                    ch.read(buf);
                    buf.flip();
                    String msg = StandardCharsets.UTF_8.decode(buf).toString();
                    ch.write(StandardCharsets.UTF_8.encode("echo:" + msg));
                } catch (IOException e) { /* 끝 */ }
            });
            t.start();
            String reply;
            long t0 = System.nanoTime();
            try (SocketChannel c = SocketChannel.open(addr)) {
                c.write(StandardCharsets.UTF_8.encode("ping"));
                ByteBuffer buf = ByteBuffer.allocate(64);
                c.read(buf);
                buf.flip();
                reply = StandardCharsets.UTF_8.decode(buf).toString();
            }
            long us = (System.nanoTime() - t0) / 1000;
            t.join();
            System.out.println("  bind 뒤 소켓 파일 생김? " + fileThere + ", 응답 \"" + reply + "\", 왕복 " + us + "µs, 서버 주소 " + server.getLocalAddress());
        }
        System.out.println("  채널을 닫은 뒤 소켓 파일 남음? " + Files.exists(sock) + " (직접 지워야 해요)");
        Files.deleteIfExists(sock);
        List<Integer> l = Stream.of(1, 2).toList();
        List<Integer> m = Stream.of(1, 2).collect(Collectors.toList());
        m.add(3);
        String lm;
        try { l.add(3); lm = "추가됨"; } catch (UnsupportedOperationException e) { lm = "UOE"; }
        System.out.println("  덤: Stream.toList()(16)에 add → " + lm + " | collect(Collectors.toList())에 add → " + m + " | toList는 null 허용? " + Stream.of(1, null).toList());
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
