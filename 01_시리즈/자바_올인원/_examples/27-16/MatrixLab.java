import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/**
 * 27-16 기능별 버전 매트릭스 — JDK 25의 javac로 --release 8 ~ 25를 모두 돌려, 기능마다 "어느 버전부터 컴파일되는지"를 자동으로 표로 만들어요.
 * 칸: O 컴파일됨 | △ 사용 중단 경고 | ▲ 제거 예정 경고 | · 안 됨. 미리보기 기간은 지금의 javac로는 재현되지 않아서 '·'로 보여요.
 * 파일은 work/에만 두고 지워요.
 */
public class MatrixLab {
    static final Path W = Path.of("work");
    static final int FIRST = 8, LAST = 25;

    record Feature(String group, String name, String src) { }

    static final List<Feature> F = new ArrayList<>();
    static void add(String g, String n, String s) { F.add(new Feature(g, n, s)); }

    static {
        String L = "언어", A = "API", R = "사라짐·경고";
        add(L, "인터페이스 private 메서드", "interface A { private int f() { return 1; } default int g() { return f(); } }");
        add(L, "익명 클래스 다이아몬드", "class A { java.util.Comparator<String> c = new java.util.Comparator<>() { public int compare(String a, String b) { return 0; } }; }");
        add(L, "var 지역 변수", "class A { void f() { var x = 1; } }");
        add(L, "람다 매개변수 var", "class A { java.util.function.BinaryOperator<Integer> f = (var a, var b) -> a + b; }");
        add(L, "switch 식 ->", "class A { int f(int k) { return switch (k) { case 1 -> 2; default -> 0; }; } }");
        add(L, "텍스트 블록", "class A { String s = \"\"\"\n    hi\n    \"\"\"; }");
        add(L, "record", "record A(int x) { }");
        add(L, "instanceof 패턴", "class A { int f(Object o) { return o instanceof String s ? s.length() : 0; } }");
        add(L, "sealed", "sealed interface A permits B { } final class B implements A { }");
        add(L, "switch 패턴 + when", "class A { int f(Object o) { return switch (o) { case Integer i when i > 0 -> i; default -> 0; }; } }");
        add(L, "레코드 패턴", "class A { record P(int x) { } int f(Object o) { return o instanceof P(int x) ? x : 0; } }");
        add(L, "_ 를 변수 이름으로", "class A { void f() { int _ = 1; } }");
        add(L, "간결한 소스 파일", "void main() { IO.println(1); }");
        add(L, "import module", "import module java.base; class A { List<String> f() { return List.of(); } }");
        add(L, "super() 앞의 문장", "class A { final int x; A(int v) { x = v; super(); } }");
        add(L, "기본형 패턴(25에도 미리보기)", "class A { String f(int i) { return switch (i) { case int x when x > 0 -> \"p\"; case int x -> \"n\"; }; } }");

        add(A, "List.of · ProcessHandle", "class A { Object f() { return java.util.List.of(ProcessHandle.current().pid()); } }");
        add(A, "List.copyOf · orElseThrow()", "class A { Object f(java.util.Optional<Integer> o) { return java.util.List.copyOf(java.util.List.of(o.orElseThrow())); } }");
        add(A, "String.strip · HttpClient", "class A { Object f() { return \" a \".strip() + java.net.http.HttpClient.newHttpClient(); } }");
        add(A, "Collectors.teeing", "class A { Object f() { return java.util.stream.Stream.of(1).collect(java.util.stream.Collectors.teeing(java.util.stream.Collectors.counting(), java.util.stream.Collectors.counting(), Long::sum)); } }");
        add(A, "String.formatted", "class A { String f() { return \"%d\".formatted(1); } }");
        add(A, "Stream.toList", "class A { Object f() { return java.util.stream.Stream.of(1).toList(); } }");
        add(A, "HexFormat · RandomGenerator", "class A { Object f() { return java.util.HexFormat.of() + \"\" + java.util.random.RandomGenerator.getDefault(); } }");
        add(A, "SimpleFileServer", "class A { Object f() { return com.sun.net.httpserver.SimpleFileServer.OutputLevel.INFO; } }");
        add(A, "HashMap.newHashMap", "class A { Object f() { return java.util.HashMap.newHashMap(4); } }");
        add(A, "Thread.ofVirtual · reversed()", "class A { Object f(java.util.List<Integer> l) { return Thread.ofVirtual() + \"\" + l.reversed(); } }");
        add(A, "FFM Arena", "class A { Object f() { return java.lang.foreign.Arena.ofConfined(); } }");
        add(A, "Gatherers · ClassFile", "class A { Object f() { return java.util.stream.Gatherers.windowFixed(2) + \"\" + java.lang.classfile.ClassFile.of(); } }");
        add(A, "ScopedValue · KDF", "class A { Object f() throws Exception { return ScopedValue.newInstance() + \"\" + javax.crypto.KDF.getInstance(\"HKDF-SHA256\"); } }");
        add(A, "StructuredTaskScope(25에도 미리보기)", "class A { Object f() throws Exception { return java.util.concurrent.StructuredTaskScope.open(); } }");

        add(R, "JAXB javax.xml.bind", "class A { Object f() throws Exception { return javax.xml.bind.JAXBContext.newInstance(A.class); } }");
        add(R, "CORBA org.omg.CORBA", "class A { Object f() { return org.omg.CORBA.ORB.init(); } }");
        add(R, "Thread.stop(Throwable)", "class A { @SuppressWarnings(\"all\") void f(Thread t) { t.stop(new Error()); } }");
        add(R, "Pack200", "class A { Object f() { return java.util.jar.Pack200.newPacker(); } }");
        add(R, "Nashorn 엔진 팩터리", "class A { Object f() { return new jdk.nashorn.api.scripting.NashornScriptEngineFactory(); } }");
        add(R, "RMI Activation", "class A { Class<?> f() { return java.rmi.activation.Activatable.class; } }");
        add(R, "new Integer(5)", "class A { Object f() { return new Integer(5); } }");
        add(R, "finalize() 재정의", "class A { @Override protected void finalize() { } }");
        add(R, "new SecurityManager()", "class A { Object f() { return new SecurityManager(); } }");
        add(R, "extends java.applet.Applet", "class A extends java.applet.Applet { }");
        add(R, "List와 Deque 함께 구현", "abstract class A<E> implements java.util.List<E>, java.util.Deque<E> { }");
    }

    static int seq;

    static char cell(String src, int rel) throws IOException {
        Path dir = W.resolve("p" + (seq++));
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("A.java"), src);
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err),
                "--release", String.valueOf(rel), "-Xlint:deprecation,removal", "-Xlint:-options", "-d", dir.toString(), dir.resolve("A.java").toString());
        if (rc != 0) return '·';
        String e = err.toString();
        if (e.contains("[removal]")) return '▲';
        if (e.contains("[deprecation]")) return '△';
        return 'O';
    }

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        long t0 = System.nanoTime();
        try {
            StringBuilder head = new StringBuilder();
            for (int r = FIRST; r <= LAST; r++) head.append(String.format("%-3d", r));
            Map<String, List<String>> lines = new LinkedHashMap<>();
            Map<String, String> summary = new LinkedHashMap<>();
            for (Feature f : F) {
                StringBuilder row = new StringBuilder();
                List<String> segs = new ArrayList<>();
                int start = -1;
                for (int r = FIRST; r <= LAST; r++) {
                    char c = cell(f.src(), r);
                    row.append(c).append("  ");
                    if (c != '·' && start < 0) start = r;
                    if ((c == '·' || r == LAST) && start >= 0) {
                        int end = c == '·' ? r - 1 : r;
                        segs.add((start == FIRST ? "≤8" : String.valueOf(start)) + (end == start ? "" : "~" + (end == LAST ? "25" : String.valueOf(end))));
                        start = -1;
                    }
                }
                lines.computeIfAbsent(f.group(), k -> new ArrayList<>()).add(String.format("  %-30s %s", f.name(), row.toString().stripTrailing()));
                summary.put(f.name(), segs.isEmpty() ? "어느 --release로도 안 됨(미리보기)" : String.join(", ", segs));
            }
            System.out.println("JDK 25의 javac로 --release 8 ~ 25 (O 컴파일됨 · △ 사용 중단 경고 · ▲ 제거 예정 경고 · · 안 됨)");
            for (var e : lines.entrySet()) {
                System.out.printf("%n[%s]%n  %-30s %s%n", e.getKey(), "", head.toString().stripTrailing());
                e.getValue().forEach(System.out::println);
            }
            System.out.println("\n자동 요약(컴파일되는 --release 구간)");
            summary.forEach((k, v) -> System.out.println("  " + k + ": " + v));
            System.out.printf("%n javac 실행 %d번, %.1f초%n", seq, (System.nanoTime() - t0) / 1e9);
        } finally {
            clean();
        }
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
