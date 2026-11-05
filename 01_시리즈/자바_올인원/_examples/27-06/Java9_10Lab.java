import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/**
 * 27-06 Java 9·10 — ① javac --release 8·9·10으로 기능이 생긴 버전 확인, ② 강한 캡슐화(InaccessibleObjectException·--add-opens),
 * ③ JShell API, ④ Compact Strings(문자열 메모리), ⑤ List.of·Set.of의 규칙과 실행마다 바뀌는 순서, ⑥ 기본 GC. 파일은 work/에만 두고 지워요.
 */
public class Java9_10Lab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(args); return; }
        clean();
        Files.createDirectories(W);
        try {
            probe();
            encapsulation();
            jshell();
            compactStrings();
            factories();
            defaultGc();
        } finally {
            clean();
        }
    }

    // ---------- ① 기능이 생긴 버전 ----------

    static final Map<String, String> SNIPPETS = new LinkedHashMap<>();
    static {
        SNIPPETS.put("List.of(1, 2)", "class A { Object f() { return java.util.List.of(1, 2); } }");
        SNIPPETS.put("인터페이스 private 메서드", "interface A { private int f() { return 1; } default int g() { return f(); } }");
        SNIPPETS.put("ProcessHandle.current().pid()", "class A { long f() { return ProcessHandle.current().pid(); } }");
        SNIPPETS.put("_ 를 변수 이름으로", "class A { void f() { int _ = 1; } }");
        SNIPPETS.put("var x = 1;", "class A { void f() { var x = 1; } }");
        SNIPPETS.put("List.copyOf(list)", "class A { Object f(java.util.List<Integer> l) { return java.util.List.copyOf(l); } }");
        SNIPPETS.put("Optional.orElseThrow()", "class A { int f(java.util.Optional<Integer> o) { return o.orElseThrow(); } }");
    }

    static void probe() throws IOException {
        System.out.println("① javac --release 8 · 9 · 10 — 각 기능이 컴파일되나(O/X)");
        for (var e : SNIPPETS.entrySet()) {
            StringBuilder row = new StringBuilder(String.format("  %-30s", e.getKey()));
            for (String rel : List.of("8", "9", "10")) {
                Path dir = W.resolve("p" + rel + "-" + Math.abs(e.getKey().hashCode()));
                Files.createDirectories(dir);
                Files.writeString(dir.resolve("A.java"), e.getValue());
                StringWriter err = new StringWriter();
                int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err),
                        "--release", rel, "-Xlint:-options", "-d", dir.toString(), dir.resolve("A.java").toString());
                String note = rc == 0 ? (err.toString().contains("warning") ? "O(경고)" : "O") : "X";
                row.append(String.format("%-9s", rel + ":" + note));
            }
            System.out.println(row);
        }
        System.out.println();
    }

    // ---------- ② 강한 캡슐화 ----------

    static void child(String[] args) throws Exception {
        switch (args[0]) {
            case "peek" -> {
                var f = String.class.getDeclaredField("value");
                try {
                    f.setAccessible(true);
                    System.out.print("열림: value 배열 길이 " + ((byte[]) f.get("hello")).length);
                } catch (RuntimeException e) {
                    System.out.print(e.getClass().getSimpleName());
                }
            }
            case "strings" -> {
                List<String> keep = new ArrayList<>();
                System.gc();
                long before = used();
                String unit = args[1].equals("ko") ? "\uAC00\uB098\uB2E4\uB77C" : "abcd";   // 명령줄 인자는 로캘 영향을 받아서 코드로 만들어요
                for (int i = 0; i < 200_000; i++) keep.add(unit.repeat(5) + i);
                System.gc();
                System.out.print((used() - before) / (1 << 20) + " " + keep.size());
            }
            case "order" -> System.out.print(Set.of("a", "b", "c", "d", "e", "f"));
            default -> { }
        }
    }

    static long used() {
        Runtime r = Runtime.getRuntime();
        return r.totalMemory() - r.freeMemory();
    }

    static String run(String... cmd) throws Exception {
        List<String> c = new ArrayList<>(List.of(cmd));
        ProcessBuilder pb = new ProcessBuilder(c).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.strip();
    }

    static void encapsulation() throws Exception {
        System.out.println("② 모듈과 강한 캡슐화(9 → 16 → 17) — String의 private 필드 value를 리플렉션으로 열면");
        String src = "Java9_10Lab.java";
        System.out.println("  JDK 25 기본 → " + run(JAVA, "-Dstdout.encoding=UTF-8", src, "peek"));
        System.out.println("  JDK 25 + --add-opens java.base/java.lang=ALL-UNNAMED → " + run(JAVA, "-Dstdout.encoding=UTF-8", "--add-opens", "java.base/java.lang=ALL-UNNAMED", src, "peek"));
        String j21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/java";
        if (Files.exists(Path.of(j21))) {
            String out = run(j21, "--illegal-access=permit", "-version");
            System.out.println("  JDK 21 --illegal-access=permit → " + out.lines().filter(l -> l.contains("illegal-access")).findFirst().orElse(out.lines().findFirst().orElse("")));
        }
        System.out.println("  부트 계층 모듈 " + ModuleLayer.boot().modules().size() + "개, String이 속한 모듈 " + String.class.getModule().getName()
                + ", 이 클래스의 모듈 이름 " + Java9_10Lab.class.getModule().getName() + "(이름 없는 모듈)");
        System.out.println();
    }

    // ---------- ③ JShell ----------

    static void jshell() {
        System.out.println("③ JShell(9) — 대화형 실행기를 API로도 쓸 수 있어요");
        try (jdk.jshell.JShell js = jdk.jshell.JShell.create()) {
            List<String> results = new ArrayList<>();
            for (String code : List.of("var x = 40;", "x + 2", "String greet(String n) { return \"안녕 \" + n; }", "greet(\"자바\")")) {
                js.eval(code).forEach(ev -> results.add(ev.value() == null ? "(정의)" : ev.value()));
            }
            System.out.println("  eval 결과 " + results);
        }
        System.out.println();
    }

    // ---------- ④ Compact Strings ----------

    static void compactStrings() throws Exception {
        System.out.println("④ Compact Strings(9, JEP 254) — 글자 25자 안팎 문자열 20만 개가 차지한 힙");
        String src = "Java9_10Lab.java";
        for (String[] c : new String[][] {{"영문(abcd×5 + 번호)", "en"}, {"한글(가나다라×5 + 번호)", "ko"}}) {
            String on = run(JAVA, "-Xmx512m", src, "strings", c[1]);
            String off = run(JAVA, "-Xmx512m", "-XX:-CompactStrings", src, "strings", c[1]);
            System.out.println("  " + c[0] + " 문자열: 기본(Compact) " + on.split(" ")[0] + "MB | -XX:-CompactStrings " + off.split(" ")[0] + "MB");
        }
        System.out.println();
    }

    // ---------- ⑤ 컬렉션 팩터리 ----------

    static void factories() throws Exception {
        System.out.println("⑤ List.of·Set.of·Map.of(9)과 List.copyOf(10)");
        List<String> problems = new ArrayList<>();
        try { List.of(1, 2).add(3); } catch (UnsupportedOperationException e) { problems.add("add → UOE"); }
        try { List.of(1, null); } catch (NullPointerException e) { problems.add("null → NPE"); }
        try { Set.of("a", "a"); } catch (IllegalArgumentException e) { problems.add("중복 → IAE"); }
        List<Integer> src = new ArrayList<>(List.of(1, 2));
        List<Integer> copy = List.copyOf(src);
        src.add(3);
        problems.add("copyOf 뒤 원본 수정 → 사본 " + copy + ", copyOf(사본) == 사본? " + (List.copyOf(copy) == copy));
        System.out.println("  " + problems);
        Set<String> orders = new LinkedHashSet<>();
        for (int i = 0; i < 6; i++) orders.add(run(JAVA, "Java9_10Lab.java", "order"));
        System.out.println("  Set.of(\"a\"~\"f\")를 JVM 6번 새로 띄워 출력한 순서 " + orders.size() + "가지: " + orders);
        System.out.println();
    }

    // ---------- ⑥ 기본 GC ----------

    static void defaultGc() {
        List<String> names = new ArrayList<>();
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) names.add(gc.getName());
        System.out.println("⑥ 기본 GC(9부터 G1, 8은 Parallel) — 지금 JVM의 GC " + names + " | CPU " + Runtime.getRuntime().availableProcessors()
                + "개, 최대 힙 " + Runtime.getRuntime().maxMemory() / (1 << 20) + "MB");
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
