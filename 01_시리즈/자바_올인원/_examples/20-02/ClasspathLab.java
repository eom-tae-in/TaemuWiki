import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.spi.ToolProvider;
import java.util.stream.*;

/**
 * 20-02 클래스패스와 의존성 지옥 — money 라이브러리 1.0과 2.0을 만들어 섞어 봐요.
 *   ① 1.0으로 컴파일한 앱을 2.0으로 실행 — 링크 오류 일곱 가지(실행하다가 그 줄에서)
 *   ② 같은 클래스가 두 JAR에: 먼저 찾은 것이 이긴다 + 어디서 왔나 찾기
 *   ③ 다이아몬드: A는 1.0, B는 2.0이 필요 — 어느 쪽을 골라도 하나는 깨짐
 *   ④ ClassNotFoundException · NoClassDefFoundError · "Could not initialize class"
 *   java -Dstdout.encoding=UTF-8 ClasspathLab.java
 */
public class ClasspathLab {
    static final Path W = Path.of("work");
    static final ToolProvider JAVAC = ToolProvider.findFirst("javac").orElseThrow(), JAR = ToolProvider.findFirst("jar").orElseThrow();
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] a) throws Exception {
        clean(W);
        build();
        System.out.println("\n① app(1.0으로 컴파일)을 실행");
        run("-cp app.jar:money-1.0.jar", "app.jar:money-1.0.jar", "app.Main");
        run("-cp app.jar:money-2.0.jar", "app.jar:money-2.0.jar", "app.Main");
        System.out.println("\n② 둘 다 클래스 경로에 — 순서가 정함");
        run("-cp app.jar:money-1.0.jar:money-2.0.jar", "app.jar:money-1.0.jar:money-2.0.jar", "app.Where");
        run("-cp app.jar:money-2.0.jar:money-1.0.jar", "app.jar:money-2.0.jar:money-1.0.jar", "app.Where");
        Path wild = W.resolve("wild");
        Files.createDirectories(wild);
        for (String j : List.of("money-2.0", "money-1.0", "app")) Files.copy(W.resolve(j + ".jar"), wild.resolve(j + ".jar"));
        System.out.println("   $ java -cp \"wild/*\" app.Where   (wild/에 money-2.0, money-1.0, app 순서로 복사)");
        exec(List.of(JAVA, "-Dstdout.encoding=UTF-8", "-cp", "wild/*", "app.Where")).lines().forEach(l -> System.out.println("  " + l));
        System.out.println("     펼쳐진 클래스 경로: " + exec(List.of(JAVA, "-XshowSettings:properties", "-cp", "wild/*", "-version")).lines()
                .dropWhile(l -> !l.contains("java.class.path")).limit(3).map(l -> l.replaceAll(".*= ", "").strip()).toList());
        System.out.println("   -Xlog:class+load로 출처 보기:");
        exec(List.of(JAVA, "-Xlog:class+load=info", "-cp", "app.jar:money-2.0.jar:money-1.0.jar", "app.Where")).lines()
                .filter(l -> l.contains("money.Money ")).forEach(l -> System.out.println("     " + l.replaceAll("^\\[[^]]*\\]\\[[^]]*\\]\\s*", "").replace(W.toAbsolutePath().toString(), "work")));
        System.out.println("\n③ 다이아몬드 — lib-a는 money 1.0, lib-b는 money 2.0으로 컴파일됨");
        run("-cp both.jar:lib-a.jar:lib-b.jar:money-1.0.jar", "both.jar:lib-a.jar:lib-b.jar:money-1.0.jar", "both.Main");
        run("-cp both.jar:lib-a.jar:lib-b.jar:money-2.0.jar", "both.jar:lib-a.jar:lib-b.jar:money-2.0.jar", "both.Main");
        System.out.println("\n④ 못 찾는 세 가지 방식");
        run("-cp app.jar:money-2.0.jar (Missing)", "app.jar:money-2.0.jar", "app.Missing");
    }

    // ── 소스 ───────────────────────────────────────────────
    static final String MONEY_1 = """
            package money;
            public class Money {
                public static final String VERSION = "1.0";          // 컴파일 시간 상수
                public static int SCALE = 2;
                public static String format(int won) { return String.format("%,d원", won); }
                public String currency() { return "KRW"; }
                public static Number total() { return 42; }
            }
            """;
    static final String MONEY_2 = """
            package money;
            public class Money {
                public static final String VERSION = "2.0";
                public static long SCALE = 2;                         // int → long
                public static String format(long won) { return String.format("%,d원", won); }   // int → long
                public static String currency() { return "KRW"; }     // 인스턴스 → static
                public static Integer total() { return 42; }          // Number → Integer (소스로는 호환)
                public static String newApi() { return "2.0 전용 API"; }
            }
            """;
    static final String RATE_1 = "package money; public interface Rate { double rate(); }";
    static final String RATE_2 = "package money; public interface Rate { double rate(); String name(); }";              // 추상 메서드 추가
    static final String EXCHANGE_1 = "package money; public class Exchange { public static double apply(Rate r, int won) { return won * r.rate(); } }";
    static final String EXCHANGE_2 = "package money; public class Exchange { public static double apply(Rate r, int won) { System.out.println(\"     환율 이름 \" + r.name()); return won * r.rate(); } }";
    static final String LEGACY_1 = "package money; public class Legacy { public static String hi() { return \"legacy\"; } }";   // 2.0에서 삭제
    static final String APP = """
            package app;
            import money.*;
            public class Main {
                interface Step { Object run() throws Throwable; }
                static void step(String name, Step s) {
                    try { System.out.println("   " + name + " → " + s.run()); }
                    catch (Throwable e) { System.out.println("   " + name + " → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
                }
                static class FixedRate implements Rate { public double rate() { return 0.00075; } }
                public static void main(String[] a) {
                    System.out.println("   (main 시작 — 여기까지는 문제없음)");
                    step("1 Money.VERSION", () -> Money.VERSION);
                    step("2 Money.format(1000)", () -> Money.format(1000));
                    step("3 new Money().currency()", () -> new Money().currency());
                    step("4 Money.total()", () -> Money.total());
                    step("5 Money.SCALE", () -> Money.SCALE);
                    step("6 Legacy.hi()", () -> Legacy.hi());
                    step("7 Exchange.apply(내 Rate, 1000)", () -> Exchange.apply(new FixedRate(), 1000));
                }
            }
            """;
    static final String WHERE = """
            package app;
            import java.util.*;
            public class Where {
                public static void main(String[] a) throws Exception {
                    System.out.println("   Money.VERSION 필드 읽기(리플렉션) = " + money.Money.class.getField("VERSION").get(null)
                            + " · 출처 " + money.Money.class.getProtectionDomain().getCodeSource().getLocation().getPath().replaceAll(".*/", ""));
                    List<String> copies = Collections.list(Where.class.getClassLoader().getResources("money/Money.class")).stream()
                            .map(u -> u.toString().replaceAll(".*/([^/]+\\\\.jar)!.*", "$1")).toList();
                    System.out.println("   getResources(\\"money/Money.class\\") → " + copies + "  ← 중복 탐지");
                }
            }
            """;
    static final String MISSING = """
            package app;
            public class Missing {
                static class BadInit { static int X = Integer.parseInt("숫자 아님"); }
                public static void main(String[] a) {
                    try { Class.forName("money.Legacy"); } catch (Throwable e) { System.out.println("   Class.forName(\\"money.Legacy\\") → " + e); }
                    try { money.Legacy.hi(); } catch (Throwable e) { System.out.println("   money.Legacy.hi() 직접 호출 → " + e + " ← 원인 " + e.getCause()); }
                    for (int i = 1; i <= 2; i++)
                        try { System.out.println(BadInit.X); }
                        catch (Throwable e) { System.out.println("   BadInit.X " + i + "번째 → " + e.getClass().getSimpleName() + ": " + e.getMessage()
                                + (e.getCause() != null ? "\\n       원인 " + e.getCause() : "")); }
                }
            }
            """;
    static final String LIB_A = "package liba; public class A { public static String run() { return \"lib-a: \" + money.Money.format(5000); } }";
    static final String LIB_B = "package libb; public class B { public static String run() { return \"lib-b: \" + money.Money.newApi(); } }";
    static final String BOTH = """
            package both;
            public class Main {
                public static void main(String[] a) {
                    try { System.out.println("   " + liba.A.run()); } catch (Throwable e) { System.out.println("   lib-a → " + e); }
                    try { System.out.println("   " + libb.B.run()); } catch (Throwable e) { System.out.println("   lib-b → " + e); }
                }
            }
            """;

    static void build() throws Exception {
        jarOf("money-1.0", null, Map.of("money/Money", MONEY_1, "money/Rate", RATE_1, "money/Exchange", EXCHANGE_1, "money/Legacy", LEGACY_1));
        jarOf("money-2.0", null, Map.of("money/Money", MONEY_2, "money/Rate", RATE_2, "money/Exchange", EXCHANGE_2));
        jarOf("app", "money-1.0.jar", Map.of("app/Main", APP, "app/Where", WHERE, "app/Missing", MISSING));
        jarOf("lib-a", "money-1.0.jar", Map.of("liba/A", LIB_A));
        jarOf("lib-b", "money-2.0.jar", Map.of("libb/B", LIB_B));
        jarOf("both", "lib-a.jar:lib-b.jar", Map.of("both/Main", BOTH));
        System.out.println("준비: money-1.0.jar · money-2.0.jar · app.jar(1.0으로 컴파일) · lib-a.jar(1.0) · lib-b.jar(2.0) · both.jar");
    }
    static void jarOf(String name, String cp, Map<String, String> sources) throws IOException {
        Path src = W.resolve("src-" + name), cls = W.resolve("cls-" + name);
        List<String> args = new ArrayList<>(List.of("-d", cls.toString(), "-encoding", "UTF-8"));
        if (cp != null) args.addAll(List.of("-cp", Arrays.stream(cp.split(":")).map(j -> W.resolve(j).toString()).collect(Collectors.joining(File.pathSeparator))));
        for (Map.Entry<String, String> e : sources.entrySet()) {
            Path f = src.resolve(e.getKey() + ".java");
            Files.createDirectories(f.getParent());
            Files.writeString(f, e.getValue());
            args.add(f.toString());
        }
        StringWriter err = new StringWriter();
        if (JAVAC.run(new PrintWriter(System.out), new PrintWriter(err), args.toArray(String[]::new)) != 0) throw new IllegalStateException(name + ": " + err);
        if (JAR.run(System.out, System.err, "--create", "--file", W.resolve(name + ".jar").toString(), "-C", cls.toString(), ".") != 0) throw new IllegalStateException(name);
    }
    static void run(String label, String cp, String main) throws Exception {
        System.out.println("   $ java " + label + " " + main);
        exec(List.of(JAVA, "-Dstdout.encoding=UTF-8", "-cp", cp, main)).lines().forEach(l -> System.out.println("  " + l));
    }
    static String exec(List<String> cmd) throws Exception {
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
