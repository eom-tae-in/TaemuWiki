import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.CaseTree;
import com.sun.source.tree.CatchTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.DoWhileLoopTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/** 25-01 좋은 코드란 — 같은 규칙의 두 코드를 재고, 바꾸고, 돌려 봐요. 만든 파일은 work/에만 두고 끝나면 지워요. */
public class GoodCodeLab {
    static final Path W = Path.of("work");
    static final JavaCompiler JAVAC = ToolProvider.getSystemJavaCompiler();
    static final String[] GRADES = {"VIP", "GOLD", "BASIC"};

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("hot")) {
            hot(Path.of(args[1]));
            return;
        }
        clean();
        Files.createDirectories(W);
        try {
            run();
        } finally {
            clean();
        }
    }

    static void run() throws Exception {
        String before = Files.readString(Path.of("samples/Before.java"));
        String after = Files.readString(Path.of("samples/After.java"));

        System.out.println("① 같은 규칙, 두 코드 — 컴파일러 트리 API로 잰 모양");
        metrics("Before", before);
        metrics("After", after);
        System.out.println();

        Path b1 = compileTo("b1", "Before", before), a1 = compileTo("a1", "After", after);
        Impl before1 = load(b1, "Before"), after1 = load(a1, "After");
        System.out.println("② 동작이 같은가 — 등급 3 × 금액 0~120,000(500원 간격) × 쿠폰·첫 주문·빠른 배송 = " + gridSize() + "가지");
        System.out.println("  Before vs 명세: 금액 다름 " + diffCalc(before1, 50_000) + "건, 안내 문구 다름 " + diffLabel(before1, 50_000) + "건");
        System.out.println("  After  vs 명세: 금액 다름 " + diffCalc(after1, 50_000) + "건, 안내 문구 다름 " + diffLabel(after1, 50_000) + "건");
        System.out.println();

        System.out.println("③ 변경 요청: 무료 배송 기준 50,000원 → 40,000원 (처음 찾은 한 곳만 고친다면)");
        System.out.println("  소스에 '50_000'이 나오는 횟수: Before " + count(before, "50_000") + "번, After " + count(after, "50_000") + "번");
        Impl before2 = load(compileTo("b2", "Before", before.replaceFirst("50_000", "40_000")), "Before");
        Impl after2 = load(compileTo("a2", "After", after.replaceFirst("50_000", "40_000")), "After");
        System.out.println("  Before(한 곳 고침) vs 새 명세: 금액 다름 " + diffCalc(before2, 40_000) + "건, 안내 문구 다름 "
                + diffLabel(before2, 40_000) + "건 ← 화면은 '배송비 3,000원', 결제는 무료");
        System.out.println("  After(상수 한 곳)   vs 새 명세: 금액 다름 " + diffCalc(after2, 40_000) + "건, 안내 문구 다름 "
                + diffLabel(after2, 40_000) + "건");
        System.out.println();

        System.out.println("④ 매개변수 순서 실수 — 컴파일러가 잡아 주나");
        swappedArguments();
        System.out.println();

        System.out.println("⑤ 이름은 '확인'인데 상태를 바꾸는 메서드를 assert 안에서 부르면");
        String javaBin = ProcessHandle.current().info().command().orElseThrow();
        System.out.println("  java    AssertTrap.java → " + runChild(javaBin, "samples/AssertTrap.java"));
        System.out.println("  java -ea AssertTrap.java → " + runChild(javaBin, "-ea", "samples/AssertTrap.java"));
        System.out.println();

        System.out.println("⑥ 작은 메서드로 나눈 값 — 속도와 JIT 인라이닝");
        long tb = Long.MAX_VALUE, ta = Long.MAX_VALUE;
        for (int round = 0; round < 10; round++) {   // 번갈아 10번 재고 가장 빠른 값
            tb = Math.min(tb, bench(before1));
            ta = Math.min(ta, bench(after1));
        }
        System.out.printf("  격자 %d가지 × 50번 계산(10번 중 최솟값): Before %.1f ms, After %.1f ms%n", gridSize(), tb / 1e6, ta / 1e6);
        Process p = new ProcessBuilder(javaBin, "-XX:+UnlockDiagnosticVMOptions", "-XX:+PrintInlining",
                "-Dstdout.encoding=UTF-8", "GoodCodeLab.java", "hot", a1.toString()).redirectErrorStream(true).start();
        List<String> lines = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        p.waitFor();
        List<String> inlined = lines.stream().filter(l -> l.contains("After::") && l.contains("inline (hot)"))
                .map(l -> l.replaceAll(".*After::(\\w+).*", "$1")).distinct().sorted().toList();
        System.out.println("  -XX:+PrintInlining에서 'inline (hot)'으로 표시된 After의 메서드: " + inlined);
    }

    // ---------- ① 모양 재기 ----------

    static void metrics(String name, String source) throws IOException {
        JavacTask task = (JavacTask) JAVAC.getTask(null, null, null, List.of("-proc:none"), null,
                List.of(new Src(name, source)));
        CompilationUnitTree unit = task.parse().iterator().next();
        SourcePositions pos = Trees.instance(task).getSourcePositions();
        List<String> rows = new ArrayList<>();
        int[] totals = new int[4];   // 메서드 수, 매직 넘버, 불리언 매개변수, 가장 긴 줄
        int[] max = new int[2];      // 최대 중첩, 최대 복잡도
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitMethod(MethodTree m, Void v) {
                if (m.getBody() == null || m.getName().contentEquals("<init>")) return null;
                boolean adapter = name.equals("After") && (m.getName().contentEquals("calc") || m.getName().contentEquals("label"));
                MethodStats s = new MethodStats();
                s.scan(m.getBody(), null);
                long start = unit.getLineMap().getLineNumber(pos.getStartPosition(unit, m));
                long end = unit.getLineMap().getLineNumber(pos.getEndPosition(unit, m));
                int lines = (int) (end - start + 1);
                int bools = (int) m.getParameters().stream()
                        .filter(p -> p.getType().toString().equals("boolean")).count();
                if (adapter) {
                    rows.add(m.getName() + "(실습용 어댑터, 제외)");
                    return null;
                }
                rows.add(String.format("%s(줄 %d, 중첩 %d, 복잡도 %d, 숫자 %d, boolean 인자 %d)", m.getName(), lines,
                        s.maxDepth, s.complexity, s.magic, bools));
                totals[0]++;
                totals[1] += s.magic;
                totals[2] += bools;
                totals[3] = Math.max(totals[3], lines);
                max[0] = Math.max(max[0], s.maxDepth);
                max[1] = Math.max(max[1], s.complexity);
                return null;
            }
        }.scan(unit, null);
        System.out.printf("  %-6s 메서드 %2d개 | 가장 긴 메서드 %2d줄 | 최대 중첩 %d | 최대 순환 복잡도 %2d | 메서드 안 숫자 %2d개 | boolean 인자 %d개%n",
                name, totals[0], totals[3], max[0], max[1], totals[1], totals[2]);
        System.out.println("         " + String.join(", ", rows));
    }

    /** 중첩 깊이, 순환 복잡도(1 + 갈림길 수), 메서드 안 숫자 리터럴(0과 1 제외)을 세요. */
    static final class MethodStats extends TreeScanner<Void, Void> {
        int depth, maxDepth, complexity = 1, magic;

        Void nest(Tree t) {
            depth++;
            maxDepth = Math.max(maxDepth, depth);
            Void r = super.scan(t, null);
            depth--;
            return r;
        }

        @Override public Void visitIf(IfTree t, Void v) {
            complexity++;
            scan(t.getCondition(), null);
            nest(t.getThenStatement());
            if (t.getElseStatement() instanceof IfTree) scan(t.getElseStatement(), null);   // else if는 같은 깊이
            else if (t.getElseStatement() != null) nest(t.getElseStatement());
            return null;
        }
        @Override public Void visitForLoop(ForLoopTree t, Void v) { complexity++; return nest(t.getStatement()); }
        @Override public Void visitEnhancedForLoop(EnhancedForLoopTree t, Void v) { complexity++; return nest(t.getStatement()); }
        @Override public Void visitWhileLoop(WhileLoopTree t, Void v) { complexity++; return nest(t.getStatement()); }
        @Override public Void visitDoWhileLoop(DoWhileLoopTree t, Void v) { complexity++; return nest(t.getStatement()); }
        @Override public Void visitCase(CaseTree t, Void v) {
            if (!t.getExpressions().isEmpty()) complexity++;
            return super.visitCase(t, v);
        }
        @Override public Void visitCatch(CatchTree t, Void v) { complexity++; return super.visitCatch(t, v); }
        @Override public Void visitConditionalExpression(ConditionalExpressionTree t, Void v) {
            complexity++;
            return super.visitConditionalExpression(t, v);
        }
        @Override public Void visitBinary(BinaryTree t, Void v) {
            if (t.getKind() == Tree.Kind.CONDITIONAL_AND || t.getKind() == Tree.Kind.CONDITIONAL_OR) complexity++;
            return super.visitBinary(t, v);
        }
        @Override public Void visitLiteral(LiteralTree t, Void v) {
            if (t.getValue() instanceof Number n && n.longValue() != 0 && n.longValue() != 1) magic++;
            return null;
        }
        @Override public Void visitBlock(BlockTree t, Void v) { return super.visitBlock(t, v); }
        @Override public Void visitVariable(VariableTree t, Void v) { return super.visitVariable(t, v); }
        @Override public Void visitClass(ClassTree t, Void v) { return null; }
    }

    // ---------- ②③ 동작 비교 ----------

    record Impl(Method calc, Method label) {
        long calc(String g, long a, boolean c, boolean f, boolean e) throws Exception {
            return (long) calc.invoke(null, g, a, c, f, e);
        }
        String label(String g, long a, boolean c, boolean f) throws Exception {
            return (String) label.invoke(null, g, a, c, f);
        }
    }

    /** 실습 안의 기준 구현(명세). 규칙을 문장 그대로 옮겼어요. */
    static long specDiscounted(String g, long a, boolean c, boolean f) {
        long p = a;
        if (a >= 30_000 && g.equals("VIP")) p -= a * 10 / 100;
        if (a >= 30_000 && g.equals("GOLD")) p -= a * 5 / 100;
        if (f) p -= 5_000;
        else if (c && p >= 20_000) p -= 3_000;
        return Math.max(p, 0);
    }

    static boolean specFree(String g, long discounted, long freeThreshold) {
        return g.equals("VIP") || discounted >= freeThreshold;
    }

    static long spec(String g, long a, boolean c, boolean f, boolean e, long freeThreshold) {
        long p = specDiscounted(g, a, c, f);
        return p + (specFree(g, p, freeThreshold) ? 0 : 3_000) + (e ? 2_500 : 0);
    }

    static String specLabel(String g, long a, boolean c, boolean f, long freeThreshold) {
        return specFree(g, specDiscounted(g, a, c, f), freeThreshold) ? "무료 배송" : "배송비 3,000원";
    }

    static int gridSize() {
        return GRADES.length * 241 * 8;
    }

    static int diffCalc(Impl impl, long threshold) throws Exception {
        int diff = 0;
        for (String g : GRADES)
            for (long a = 0; a <= 120_000; a += 500)
                for (int bits = 0; bits < 8; bits++) {
                    boolean c = (bits & 1) != 0, f = (bits & 2) != 0, e = (bits & 4) != 0;
                    if (impl.calc(g, a, c, f, e) != spec(g, a, c, f, e, threshold)) diff++;
                }
        return diff;
    }

    static int diffLabel(Impl impl, long threshold) throws Exception {
        int diff = 0;
        for (String g : GRADES)
            for (long a = 0; a <= 120_000; a += 500)
                for (int bits = 0; bits < 4; bits++) {
                    boolean c = (bits & 1) != 0, f = (bits & 2) != 0;
                    if (!impl.label(g, a, c, f).equals(specLabel(g, a, c, f, threshold))) diff++;
                }
        return diff * 2;   // 빠른 배송 여부와 무관한 문구라 격자 크기에 맞춰 두 배로 세요
    }

    static int count(String s, String needle) {
        int n = 0;
        for (int i = s.indexOf(needle); i >= 0; i = s.indexOf(needle, i + 1)) n++;
        return n;
    }

    // ---------- ④ 매개변수 순서 ----------

    static void swappedArguments() throws Exception {
        String primitive = """
                public class Bank1 {
                    static String transfer(long fromAccount, long toAccount, long amount) {
                        return fromAccount + "번 계좌에서 " + toAccount + "번 계좌로 " + amount + "원";
                    }
                    public static void main(String[] a) {
                        long from = 1001, to = 2002, amount = 50_000;
                        System.out.println(transfer(amount, from, to));   // 순서 실수
                    }
                }
                """;
        String typed = """
                public class Bank2 {
                    record AccountId(long value) { }
                    record Money(long won) { }
                    static String transfer(AccountId from, AccountId to, Money amount) {
                        return from.value() + "번 계좌에서 " + to.value() + "번 계좌로 " + amount.won() + "원";
                    }
                    public static void main(String[] a) {
                        AccountId from = new AccountId(1001), to = new AccountId(2002);
                        Money amount = new Money(50_000);
                        System.out.println(transfer(amount, from, to));   // 같은 실수
                    }
                }
                """;
        Result r1 = compile("bank1", "Bank1", primitive);
        System.out.println("  long 세 개      : 컴파일 오류 " + r1.errors.size() + "개 → 실행하면 '" + runMain(r1.dir, "Bank1") + "'");
        Result r2 = compile("bank2", "Bank2", typed);
        System.out.println("  AccountId·Money : 컴파일 오류 " + r2.errors.size() + "개 → " + r2.errors.getFirst());
    }

    // ---------- ⑥ ----------

    static long bench(Impl impl) throws Exception {
        long sink = 0, t0 = System.nanoTime();
        for (int rep = 0; rep < 50; rep++)
            for (String g : GRADES)
                for (long a = 0; a <= 120_000; a += 500)
                    for (int bits = 0; bits < 8; bits++)
                        sink += impl.calc(g, a, (bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0);
        long t = System.nanoTime() - t0;
        if (sink == 42) System.out.print("");
        return t;
    }

    /** 자식 JVM: After를 뜨겁게 돌려 인라이닝 기록을 남겨요(리플렉션 없이 직접 부르도록 MethodHandle 대신 정적 호출 경로를 씀). */
    static void hot(Path dir) throws Exception {
        try (URLClassLoader cl = new URLClassLoader(new URL[] {dir.toUri().toURL()})) {
            Class<?> after = cl.loadClass("After");
            Method calc = after.getMethod("calc", String.class, long.class, boolean.class, boolean.class, boolean.class);
            long sink = 0;
            for (int rep = 0; rep < 300; rep++)
                for (String g : GRADES)
                    for (long a = 0; a <= 120_000; a += 500)
                        for (int bits = 0; bits < 8; bits++)
                            sink += (long) calc.invoke(null, g, a, (bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0);
            System.out.println("sink " + sink);
        }
    }

    // ---------- 컴파일·실행 도우미 ----------

    record Result(Path dir, List<String> errors) { }

    static final class Src extends SimpleJavaFileObject {
        final String code;
        Src(String className, String code) {
            super(Path.of(className + ".java").toUri(), JavaFileObject.Kind.SOURCE);
            this.code = code;
        }
        @Override public CharSequence getCharContent(boolean ignore) { return code; }
    }

    static Result compile(String dirName, String className, String source) throws IOException {
        Path dir = W.resolve(dirName);
        Files.createDirectories(dir);
        DiagnosticCollector<JavaFileObject> dc = new DiagnosticCollector<>();
        try (StandardJavaFileManager fm = JAVAC.getStandardFileManager(dc, Locale.ROOT, StandardCharsets.UTF_8)) {
            JAVAC.getTask(null, fm, dc, List.of("-d", dir.toString(), "-proc:none", "-encoding", "UTF-8"), null,
                    List.of(new Src(className, source))).call();
        }
        List<String> errors = dc.getDiagnostics().stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                .map(d -> d.getLineNumber() + "번째 줄: " + d.getMessage(Locale.ROOT).lines().findFirst().orElse(""))
                .toList();
        return new Result(dir, errors);
    }

    static Path compileTo(String dirName, String className, String source) throws IOException {
        Result r = compile(dirName, className, source);
        if (!r.errors.isEmpty()) throw new IllegalStateException(r.errors.toString());
        return r.dir;
    }

    static Impl load(Path dir, String className) throws Exception {
        URLClassLoader cl = new URLClassLoader(new URL[] {dir.toUri().toURL()});
        Class<?> c = cl.loadClass(className);
        return new Impl(c.getMethod("calc", String.class, long.class, boolean.class, boolean.class, boolean.class),
                c.getMethod("label", String.class, long.class, boolean.class, boolean.class));
    }

    static String runMain(Path dir, String className) throws Exception {
        String javaBin = ProcessHandle.current().info().command().orElseThrow();
        return runChild(javaBin, "-cp", dir.toString(), className);
    }

    static String runChild(String... cmd) throws Exception {
        List<String> c = new ArrayList<>(List.of(cmd));
        c.add(1, "-Dstdout.encoding=UTF-8");
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines()
                .filter(l -> !l.startsWith("Picked up JAVA_TOOL_OPTIONS")).reduce((x, y) -> x + "\n" + y).orElse("").strip();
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
