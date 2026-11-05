import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/** 25-07 API 설계 원칙 — 반환 값·예외·호환성을 실제로 컴파일하고 돌려 봐요. 파일은 work/에만 두고 지워요. */
public class ApiLab {
    static final Path W = Path.of("work");
    static final JavaCompiler JAVAC = ToolProvider.getSystemJavaCompiler();

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("optalloc")) {
            optionalAllocChild();
            return;
        }
        clean();
        Files.createDirectories(W);
        try {
            returns();
            optionalCost();
            exceptions();
            compatibility();
            deprecation();
        } finally {
            clean();
        }
    }

    // ---------- ① 없음을 돌려주는 세 방법 ----------

    record User(String id, String email) { }
    static final Map<String, User> DB = Map.of("kim", new User("kim", "kim@lab.test"));

    static User findOrNull(String id) { return DB.get(id); }
    static Optional<User> find(String id) { return Optional.ofNullable(DB.get(id)); }
    static List<String> ordersOrNull(String id) { return id.equals("kim") ? List.of("o1", "o2") : null; }
    static List<String> orders(String id) { return id.equals("kim") ? List.of("o1", "o2") : List.of(); }

    static final class Cart {
        private final List<String> items = new ArrayList<>(List.of("펜"));
        List<String> itemsRaw() { return items; }                          // 내부 리스트를 그대로
        List<String> itemsView() { return Collections.unmodifiableList(items); }
        List<String> itemsCopy() { return List.copyOf(items); }
    }

    static void returns() {
        System.out.println("① '없음'을 돌려주는 방법 — null · Optional · 빈 컬렉션");
        String a;
        try { a = findOrNull("lee").email(); } catch (NullPointerException e) { a = "NPE(" + e.getMessage() + ")"; }
        System.out.println("  findOrNull(\"lee\").email() → " + a);
        System.out.println("  find(\"lee\").map(User::email).orElse(\"(없음)\") → " + find("lee").map(User::email).orElse("(없음)"));
        int n = 0;
        try { for (String o : ordersOrNull("lee")) n++; } catch (NullPointerException e) { n = -1; }
        int m = 0;
        for (String o : orders("lee")) m++;
        System.out.println("  for (o : ordersOrNull(\"lee\")) → " + (n < 0 ? "NPE" : n + "개") + " | for (o : orders(\"lee\")) → " + m
                + "개 | List.of()는 같은 객체? " + (orders("lee") == orders("park")));
        Cart cart = new Cart();
        cart.itemsRaw().add("몰래 추가");
        String viewAdd;
        try { cart.itemsView().add("x"); viewAdd = "가능"; } catch (UnsupportedOperationException e) { viewAdd = "UOE"; }
        List<String> copy = cart.itemsCopy();
        List<String> view = cart.itemsView();
        cart.itemsRaw().add("나중 추가");
        System.out.println("  내부 리스트를 그대로 돌려주면 밖에서 추가 가능 → " + cart.itemsRaw().subList(0, 2) + " | 보기(view)로 추가 → " + viewAdd
                + " | 나중 변경이 보기에는 " + view.size() + "개, 복사본에는 " + copy.size() + "개");
        System.out.println();
    }

    // ---------- ② Optional의 비용 ----------

    static Optional<String> maybe(int i) { return (i & 7) == 0 ? Optional.empty() : Optional.of("v"); }

    static void optionalAllocChild() {
        var mx = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long tid = Thread.currentThread().threadId();
        long sum = 0;
        for (int r = 0; r < 20; r++) for (int i = 0; i < 1_000_000; i++) sum += maybe(i).map(String::length).orElse(0);   // 워밍업
        long a0 = mx.getThreadAllocatedBytes(tid), t0 = System.nanoTime();
        for (int i = 0; i < 10_000_000; i++) sum += maybe(i).map(String::length).orElse(0);
        long a1 = mx.getThreadAllocatedBytes(tid), t1 = System.nanoTime();
        System.out.printf("호출당 %.1f 바이트, %.2f ns (합 %d)%n", (a1 - a0) / 1e7, (t1 - t0) / 1e7, sum);
    }

    static void optionalCost() throws Exception {
        System.out.println("② Optional의 비용 — 1,000만 번 maybe(i).map(String::length).orElse(0)");
        String javaBin = ProcessHandle.current().info().command().orElseThrow();
        for (String opt : new String[] {"-XX:+DoEscapeAnalysis", "-XX:-DoEscapeAnalysis"}) {
            System.out.println("  " + (opt.contains("+") ? "탈출 분석 켬(기본)" : "탈출 분석 끔      ") + " → "
                    + run(javaBin, opt, "-Dstdout.encoding=UTF-8", "ApiLab.java", "optalloc"));
        }
        System.out.println();
    }

    // ---------- ③ 예외 ----------

    static void exceptions() throws Exception {
        System.out.println("③ 예외 — 검사 예외와 람다, 추상화에 맞는 예외");
        String src = """
                import java.nio.file.*; import java.util.*;
                public class E1 { public static void main(String[] a) {
                    List<Path> ps = List.of(Path.of("a.txt"));
                    ps.stream().map(p -> Files.readString(p)).toList(); } }
                """;
        System.out.println("  스트림 람다 안에서 Files.readString(검사 예외 IOException) → " + errors("e1", "E1", src));
        Path missing = W.resolve("missing-order.txt");
        try (Stream<Path> s = Stream.of(missing)) {
            s.map(p -> {
                try { return Files.readString(p); } catch (IOException e) { throw new java.io.UncheckedIOException("주문서를 읽지 못했어요: " + p.getFileName(), e); }
            }).toList();
        } catch (java.io.UncheckedIOException e) {
            System.out.println("  UncheckedIOException으로 감싸기 → " + e.getMessage() + " ← 원인 " + e.getCause().getClass().getSimpleName());
        }
        try {
            new OrderRepository().find("o-404");
        } catch (OrderNotFoundException e) {
            System.out.println("  저장소 예외를 도메인 예외로 → " + e.getClass().getSimpleName() + ": " + e.getMessage() + " (원인 "
                    + e.getCause().getClass().getSimpleName() + ")");
        }
        System.out.println();
    }

    static final class OrderNotFoundException extends RuntimeException {
        OrderNotFoundException(String id, Throwable cause) { super("주문 " + id + "을(를) 찾을 수 없어요", cause); }
    }

    static final class OrderRepository {
        String find(String id) {
            try {
                throw new java.sql.SQLException("no rows", "02000");   // 원래는 JDBC 호출
            } catch (java.sql.SQLException e) {
                throw new OrderNotFoundException(id, e);                 // 낮은 계층 예외를 추상화에 맞게
            }
        }
    }

    // ---------- ④ 호환성 ----------

    record Change(String name, String v1, String v2) { }

    static void compatibility() throws Exception {
        System.out.println("④ 라이브러리를 v1 → v2로 바꿨을 때: 옛 클라이언트를 다시 컴파일하지 않고 실행 / 다시 컴파일");
        String javaBin = ProcessHandle.current().info().command().orElseThrow();
        List<Change> changes = List.of(
                new Change("매개변수 넓히기 List → Collection",
                        "package lib; public class Api { public static int count(java.util.List<?> xs) { return xs.size(); } }",
                        "package lib; public class Api { public static int count(java.util.Collection<?> xs) { return xs.size(); } }"),
                new Change("오버로드 추가 print(Integer)",
                        "package lib; public class Api { public static String print(String s) { return \"S\"; } }",
                        "package lib; public class Api { public static String print(String s) { return \"S\"; } public static String print(Integer i) { return \"I\"; } }"),
                new Change("throws IOException 추가",
                        "package lib; public class Api { public static String load() { return \"ok\"; } }",
                        "package lib; public class Api { public static String load() throws java.io.IOException { return \"ok\"; } }"),
                new Change("enum 상수 추가",
                        "package lib; public enum Api { CARD, TRANSFER }",
                        "package lib; public enum Api { CARD, TRANSFER, POINT }"),
                new Change("두 인터페이스에 같은 default 추가",
                        "package lib; public interface Api { }",
                        "package lib; public interface Api { default String name() { return \"Api\"; } }"));
        List<String> clients = List.of(
                "import lib.Api; public class Client { public static void main(String[] a) { System.out.print(Api.count(java.util.List.of(1, 2, 3))); } }",
                "import lib.Api; public class Client { public static void main(String[] a) { System.out.print(Api.print(null)); } }",
                "import lib.Api; public class Client { public static void main(String[] a) { System.out.print(Api.load()); } }",
                """
                import lib.Api; public class Client { public static void main(String[] a) {
                    for (Api p : Api.values()) System.out.print(switch (p) { case CARD -> "카드 "; case TRANSFER -> "이체 "; }); } }
                """,
                """
                import lib.Api; public class Client {
                    interface Named { default String name() { return "Named"; } }
                    static class Thing implements Api, Named { }
                    public static void main(String[] a) { System.out.print(new Thing().name()); } }
                """);
        for (int i = 0; i < changes.size(); i++) {
            Change c = changes.get(i);
            Path v1 = W.resolve("c" + i + "/v1"), v2 = W.resolve("c" + i + "/v2"), cl = W.resolve("c" + i + "/client");
            compileTo(v1, null, "lib/Api", c.v1());
            compileTo(v2, null, "lib/Api", c.v2());
            compileTo(cl, v1, "Client", clients.get(i));
            String old = run(javaBin, "-Dstdout.encoding=UTF-8", "-cp", v2 + java.io.File.pathSeparator + cl, "Client");
            List<String> errs = diagnostics(W.resolve("c" + i + "/client2"), v2, "Client", clients.get(i));
            System.out.printf("  %-24s 옛 클라이언트 실행 → %s%n  %-24s 다시 컴파일 → %s%n", c.name(), shorten(old), "",
                    errs.isEmpty() ? "성공" : "오류 " + errs);
        }
        System.out.println();
    }

    static String shorten(String s) {
        String first = s.lines().findFirst().orElse("");
        return first.replace("Exception in thread \"main\" ", "");
    }

    // ---------- ⑤ 폐기 ----------

    static void deprecation() throws Exception {
        System.out.println("⑤ 폐기 표시 — @Deprecated(since, forRemoval)를 쓰는 쪽이 받는 경고");
        Path lib = W.resolve("dep/lib");
        compileTo(lib, null, "lib/Money", """
                package lib;
                public final class Money {
                    /** @deprecated 소수점 오차가 생겨요. {@link #ofWon(long)}을 쓰세요. */
                    @Deprecated(since = "2.0", forRemoval = true)
                    public static double toDouble(long won) { return won; }
                    @Deprecated(since = "1.5")
                    public static long legacyRound(long won) { return won; }
                    public static long ofWon(long won) { return won; }
                }
                """);
        List<String> warns = diagnosticsAll(W.resolve("dep/client"), lib, "UseMoney", """
                import lib.Money;
                public class UseMoney { public static void main(String[] a) { Money.toDouble(10); Money.legacyRound(10); Money.ofWon(10); } }
                """);
        for (String w : warns) System.out.println("  " + w);
    }

    // ---------- 도우미 ----------

    static final class Src extends SimpleJavaFileObject {
        final String code;
        Src(String name, String code) { super(Path.of(name + ".java").toUri(), JavaFileObject.Kind.SOURCE); this.code = code; }
        @Override public CharSequence getCharContent(boolean b) { return code; }
    }

    static List<Diagnostic<? extends JavaFileObject>> compileRaw(Path out, Path cp, String name, String src, List<String> extra) throws IOException {
        Files.createDirectories(out);
        DiagnosticCollector<JavaFileObject> dc = new DiagnosticCollector<>();
        List<String> opts = new ArrayList<>(List.of("-d", out.toString(), "-proc:none"));
        if (cp != null) opts.addAll(List.of("-cp", cp.toString()));
        opts.addAll(extra);
        try (StandardJavaFileManager fm = JAVAC.getStandardFileManager(dc, Locale.ROOT, StandardCharsets.UTF_8)) {
            JAVAC.getTask(null, fm, dc, opts, null, List.of(new Src(name, src))).call();
        }
        return new ArrayList<>(dc.getDiagnostics());
    }

    static List<String> diagnostics(Path out, Path cp, String name, String src) throws IOException {
        return compileRaw(out, cp, name, src, List.of()).stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                .map(d -> d.getMessage(Locale.ROOT).lines().findFirst().orElse("")).toList();
    }

    static List<String> diagnosticsAll(Path out, Path cp, String name, String src) throws IOException {
        return compileRaw(out, cp, name, src, List.of("-Xlint:deprecation,removal")).stream()
                .map(d -> d.getKind() + ": " + d.getMessage(Locale.ROOT).lines().findFirst().orElse("")).toList();
    }

    static void compileTo(Path out, Path cp, String name, String src) throws IOException {
        List<String> errs = diagnostics(out, cp, name, src);
        if (!errs.isEmpty()) throw new IllegalStateException(name + ": " + errs);
    }

    static String errors(String dir, String name, String src) throws IOException {
        List<String> e = diagnostics(W.resolve(dir), null, name, src);
        return e.size() + "개 " + e;
    }

    static String run(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines()
                .filter(l -> !l.startsWith("Picked up")).reduce((x, y) -> x + "\n" + y).orElse("").strip();
        p.waitFor();
        return out;
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
