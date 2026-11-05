import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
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
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/** 25-08 리팩터링 — 특성 테스트(골든 마스터)를 안전망으로, 작은 단계로 바꾸며 매번 확인해요. 컴파일 결과는 work/에. */
public class RefactorLab {
    static final Path W = Path.of("work");
    static final JavaCompiler JAVAC = ToolProvider.getSystemJavaCompiler();
    static final String[] TYPES = {"CAR", "TRUCK", "EV"};
    static final String[] STEPS = {"Step0", "Step1", "Step2", "Step3bug", "Step3", "Step4", "Step4fast"};

    record Input(String type, int minutes, boolean weekend, boolean coupon, int level) {
        @Override public String toString() { return type + " " + minutes + "분 " + (weekend ? "주말" : "평일") + (coupon ? " 쿠폰" : "") + " 등급" + level; }
    }

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            run();
        } finally {
            clean();
        }
    }

    static void run() throws Exception {
        List<Input> grid = new ArrayList<>();
        for (String t : TYPES)
            for (int m = 0; m <= 600; m += 5)
                for (int bits = 0; bits < 4; bits++)
                    for (int lv = 0; lv <= 2; lv++) grid.add(new Input(t, m, (bits & 1) != 0, (bits & 2) != 0, lv));
        List<Input> sample = new ArrayList<>();
        for (String t : TYPES)
            for (int m : new int[] {0, 15, 45, 95, 125, 205, 333})
                sample.add(new Input(t, m, m % 2 == 1, m > 100, m % 3));

        Method legacy = load("Step0");
        List<Long> golden = new ArrayList<>();
        for (Input in : grid) golden.add(call(legacy, in));
        System.out.println("① 특성 테스트(골든 마스터) — 고치기 전 코드의 지금 동작을 그대로 기록");
        System.out.println("  입력 격자: 차종 3 × 0~600분(5분 간격) × 주말·쿠폰 4 × 회원 등급 3 = " + grid.size()
                + "가지, 손으로 고른 표본 " + sample.size() + "가지");
        System.out.println("  기록 예: " + grid.get(7) + " → " + golden.get(7) + "원, " + grid.get(1500) + " → " + golden.get(1500) + "원");
        System.out.println();

        System.out.println("② 단계마다 바꾸고 바로 확인 — 격자 전체와 표본으로");
        for (String step : STEPS) {
            Method m = load(step);
            int diff = 0;
            String firstDiff = null;
            for (int i = 0; i < grid.size(); i++) {
                long got = call(m, grid.get(i));
                if (got != golden.get(i)) {
                    if (firstDiff == null) firstDiff = grid.get(i) + ": 기대 " + golden.get(i) + "원, 실제 " + got + "원";
                    diff++;
                }
            }
            int sampleDiff = 0;
            for (Input in : sample) if (call(m, in) != call(legacy, in)) sampleDiff++;
            Shape s = shape(step);
            System.out.printf("  %-9s 격자 차이 %4d건 | 표본 차이 %d건 | 메서드 %2d개, 가장 긴 %2d줄, 최대 중첩 %d, 메서드 안 숫자 %2d개%s%n",
                    step, diff, sampleDiff, s.methods, s.longest, s.depth, s.magic, firstDiff == null ? "" : "\n            첫 차이 → " + firstDiff);
        }
        System.out.println();

        System.out.println("③ 성능은 그대로인가 — 격자 전체를 200번(10번 중 최솟값)");
        Method a = load("Step0"), b = load("Step4"), c = load("Step4fast");
        long ta = Long.MAX_VALUE, tb = Long.MAX_VALUE, tc = Long.MAX_VALUE;
        for (int r = 0; r < 10; r++) {
            ta = Math.min(ta, bench(a, grid));
            tb = Math.min(tb, bench(b, grid));
            tc = Math.min(tc, bench(c, grid));
        }
        System.out.printf("  Step0 %.1f ms | Step4 %.1f ms | Step4fast(values() 캐시) %.1f ms (리플렉션 호출 포함)%n", ta / 1e6, tb / 1e6, tc / 1e6);
    }

    static long bench(Method m, List<Input> grid) throws Exception {
        long t0 = System.nanoTime(), sink = 0;
        for (int r = 0; r < 200; r++) for (Input in : grid) sink += call(m, in);
        if (sink == 42) System.out.print("");
        return System.nanoTime() - t0;
    }

    static long call(Method m, Input in) throws Exception {
        return (long) m.invoke(null, in.type(), in.minutes(), in.weekend(), in.coupon(), in.level());
    }

    // ---------- 모양 재기(25-01의 측정기를 줄인 것) ----------

    record Shape(int methods, int longest, int depth, int magic) { }

    static Shape shape(String step) throws IOException {
        String src = Files.readString(Path.of("samples", step + ".java"));
        JavacTask task = (JavacTask) JAVAC.getTask(null, null, null, List.of("-proc:none"), null, List.of(new Src(step, src)));
        CompilationUnitTree unit = task.parse().iterator().next();
        SourcePositions pos = Trees.instance(task).getSourcePositions();
        int[] r = new int[4];
        new TreeScanner<Void, Void>() {
            @Override public Void visitMethod(MethodTree mt, Void v) {
                if (mt.getBody() == null || mt.getName().contentEquals("<init>")) return null;
                boolean adapter = step.startsWith("Step4") && mt.getParameters().size() == 5;
                if (adapter) return null;
                r[0]++;
                long lines = unit.getLineMap().getLineNumber(pos.getEndPosition(unit, mt))
                        - unit.getLineMap().getLineNumber(pos.getStartPosition(unit, mt)) + 1;
                r[1] = (int) Math.max(r[1], lines);
                int[] depth = {0, 0};
                int[] magic = {0};
                new TreeScanner<Void, Void>() {
                    @Override public Void visitIf(IfTree t, Void x) {
                        scan(t.getCondition(), null);
                        depth[0]++;
                        depth[1] = Math.max(depth[1], depth[0]);
                        scan(t.getThenStatement(), null);
                        depth[0]--;
                        if (t.getElseStatement() instanceof IfTree) scan(t.getElseStatement(), null);
                        else if (t.getElseStatement() != null) {
                            depth[0]++;
                            depth[1] = Math.max(depth[1], depth[0]);
                            scan(t.getElseStatement(), null);
                            depth[0]--;
                        }
                        return null;
                    }
                    @Override public Void visitLiteral(LiteralTree t, Void x) {
                        if (t.getValue() instanceof Number n && n.longValue() > 1) magic[0]++;
                        return null;
                    }
                    @Override public Void visitConditionalExpression(ConditionalExpressionTree t, Void x) { return super.visitConditionalExpression(t, x); }
                    @Override public Void visitBinary(BinaryTree t, Void x) { return super.visitBinary(t, x); }
                }.scan(mt.getBody(), null);
                r[2] = Math.max(r[2], depth[1]);
                r[3] += magic[0];
                return null;
            }
        }.scan(unit, null);
        return new Shape(r[0], r[1], r[2], r[3]);
    }

    // ---------- 컴파일·불러오기 ----------

    static final class Src extends SimpleJavaFileObject {
        final String code;
        Src(String name, String code) { super(Path.of(name + ".java").toUri(), JavaFileObject.Kind.SOURCE); this.code = code; }
        @Override public CharSequence getCharContent(boolean b) { return code; }
    }

    static Method load(String step) throws Exception {
        Path out = W.resolve(step);
        if (!Files.exists(out)) {
            Files.createDirectories(out);
            try (StandardJavaFileManager fm = JAVAC.getStandardFileManager(null, Locale.ROOT, StandardCharsets.UTF_8)) {
                Boolean ok = JAVAC.getTask(null, fm, null, List.of("-d", out.toString(), "-proc:none", "-encoding", "UTF-8"), null,
                        fm.getJavaFileObjects(Path.of("samples", step + ".java"))).call();
                if (!ok) throw new IllegalStateException(step + " 컴파일 실패");
            }
        }
        URLClassLoader cl = new URLClassLoader(new URL[] {out.toUri().toURL()});
        return cl.loadClass(step).getMethod("fee", String.class, int.class, boolean.class, boolean.class, int.class);
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }

    @SuppressWarnings("unused")
    private static Tree.Kind unused() { return Tree.Kind.IF; }
}
