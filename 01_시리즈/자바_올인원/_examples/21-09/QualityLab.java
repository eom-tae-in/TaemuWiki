import org.junit.runner.*;

import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/**
 * 21-09 커버리지와 뮤테이션 테스트 — JaCoCo와 PIT가 하는 일을 ClassFile API로 직접
 *   ① 커버리지: 바이트코드에 "여기 지나감" 탐침을 심어 줄·분기 커버리지 재기
 *   ② 뮤테이션: 조건·연산·반환을 하나씩 바꾼 변종을 만들고 테스트가 잡는지
 *   ③ 경계값 테스트를 더한 뒤 다시
 *   java -cp "junit-4.13.2.jar:hamcrest-core-1.3.jar" -Dstdout.encoding=UTF-8 QualityLab.java
 */
public class QualityLab {
    static final Path W = Path.of("work").toAbsolutePath();
    static final String TARGET = "shop.Discount";

    // ── 탐침 저장소: 계측된 코드가 부름 ─────────────────────
    public static final class Probes {
        public static boolean[] hits = new boolean[0];
        public static void hit(int id) { hits[id] = true; }
    }
    record ProbeInfo(String kind, int line, String what) { }

    // ── ① 커버리지 계측 ────────────────────────────────────
    static byte[] instrument(byte[] original, List<ProbeInfo> probes) {
        ClassDesc P = ClassDesc.of(Probes.class.getName());
        MethodTypeDesc HIT = MethodTypeDesc.of(ConstantDescs.CD_void, ConstantDescs.CD_int);
        ClassFile cf = ClassFile.of();
        return cf.transformClass(cf.parse(original), ClassTransform.transformingMethodBodies(
                m -> !m.methodName().equalsString("<init>"),
                CodeTransform.ofStateful(() -> new CodeTransform() {
                    int line = 0;
                    final List<Object[]> trampolines = new ArrayList<>();          // {탐침 라벨, 원래 목적지, 탐침 번호}
                    void probe(CodeBuilder cb, String kind, String what) {
                        probes.add(new ProbeInfo(kind, line, what));
                        cb.loadConstant(probes.size() - 1);
                        cb.invokestatic(P, "hit", HIT);
                    }
                    @Override public void accept(CodeBuilder cb, CodeElement e) {
                        if (e instanceof LineNumber ln) { cb.with(e); line = ln.line(); probe(cb, "line", ""); return; }
                        if (e instanceof BranchInstruction b && b.opcode() != Opcode.GOTO && b.opcode() != Opcode.GOTO_W) {
                            Label tramp = cb.newLabel();
                            cb.branch(b.opcode(), tramp);                             // 갈라질 때 → 탐침 → 원래 목적지
                            trampolines.add(new Object[] { tramp, b.target(), line, b.opcode() });
                            probe(cb, "branch", "떨어짐(" + b.opcode().name().toLowerCase() + " 거짓)");
                            return;
                        }
                        cb.with(e);
                    }
                    @Override public void atEnd(CodeBuilder cb) {
                        for (Object[] t : trampolines) {
                            cb.labelBinding((Label) t[0]);
                            int saved = line; line = (int) t[2];
                            probe(cb, "branch", "점프(" + ((Opcode) t[3]).name().toLowerCase() + " 참)");
                            line = saved;
                            cb.goto_((Label) t[1]);
                        }
                    }
                })));
    }

    // ── ② 뮤테이션 ────────────────────────────────────────
    static final Map<Opcode, Opcode> BOUNDARY = Map.of(Opcode.IF_ICMPLT, Opcode.IF_ICMPLE, Opcode.IF_ICMPLE, Opcode.IF_ICMPLT,
            Opcode.IF_ICMPGT, Opcode.IF_ICMPGE, Opcode.IF_ICMPGE, Opcode.IF_ICMPGT, Opcode.IFLE, Opcode.IFLT, Opcode.IFLT, Opcode.IFLE,
            Opcode.IFGT, Opcode.IFGE, Opcode.IFGE, Opcode.IFGT);
    static final Map<Opcode, Opcode> NEGATE = Map.ofEntries(Map.entry(Opcode.IF_ICMPLT, Opcode.IF_ICMPGE), Map.entry(Opcode.IF_ICMPGE, Opcode.IF_ICMPLT),
            Map.entry(Opcode.IF_ICMPLE, Opcode.IF_ICMPGT), Map.entry(Opcode.IF_ICMPGT, Opcode.IF_ICMPLE), Map.entry(Opcode.IFLE, Opcode.IFGT),
            Map.entry(Opcode.IFGT, Opcode.IFLE), Map.entry(Opcode.IFLT, Opcode.IFGE), Map.entry(Opcode.IFGE, Opcode.IFLT),
            Map.entry(Opcode.IFEQ, Opcode.IFNE), Map.entry(Opcode.IFNE, Opcode.IFEQ));
    static final Map<Opcode, Opcode> MATH = Map.of(Opcode.LMUL, Opcode.LDIV, Opcode.LDIV, Opcode.LMUL, Opcode.LADD, Opcode.LSUB, Opcode.LSUB, Opcode.LADD,
            Opcode.IMUL, Opcode.IDIV, Opcode.IADD, Opcode.ISUB);
    // javac는 "if (조건) { … }"를 "조건이 거짓이면 건너뛰기"로 바꿔서, 바이트코드의 비교는 소스와 반대
    static final Map<Opcode, String> SRC = Map.ofEntries(Map.entry(Opcode.IF_ICMPLT, ">="), Map.entry(Opcode.IF_ICMPLE, ">"),
            Map.entry(Opcode.IF_ICMPGE, "<"), Map.entry(Opcode.IF_ICMPGT, "<="), Map.entry(Opcode.IFLE, ">"), Map.entry(Opcode.IFLT, ">="),
            Map.entry(Opcode.IFGE, "<"), Map.entry(Opcode.IFGT, "<="), Map.entry(Opcode.IFEQ, "참이면"), Map.entry(Opcode.IFNE, "거짓이면"));
    static final Map<Opcode, String> OPS = Map.of(Opcode.LMUL, "*", Opcode.LDIV, "/", Opcode.LADD, "+", Opcode.LSUB, "-", Opcode.IMUL, "*", Opcode.IDIV, "/", Opcode.IADD, "+", Opcode.ISUB, "-");

    record Mutant(String desc, byte[] bytes) { }
    static List<Mutant> mutants(byte[] original) {
        ClassFile cf = ClassFile.of();
        // 먼저 바꿀 수 있는 자리 찾기
        List<Object[]> points = new ArrayList<>();                                // {순번, 종류, 원래, 바꿀 것, 줄}
        for (MethodModel m : cf.parse(original).methods()) {
            if (!m.methodName().equalsString("apply")) continue;
            int line = 0, idx = 0;
            for (CodeElement e : m.code().orElseThrow()) {
                if (e instanceof LineNumber ln) line = ln.line();
                if (e instanceof Instruction ins) {
                    Opcode op = ins.opcode();
                    if (BOUNDARY.containsKey(op)) points.add(new Object[] { idx, "경계", op, BOUNDARY.get(op), line });
                    if (NEGATE.containsKey(op)) points.add(new Object[] { idx, "부정", op, NEGATE.get(op), line });
                    if (MATH.containsKey(op)) points.add(new Object[] { idx, "연산", op, MATH.get(op), line });
                    if (op == Opcode.LRETURN) points.add(new Object[] { idx, "반환", op, null, line });
                    idx++;
                }
            }
        }
        List<Mutant> out = new ArrayList<>();
        for (Object[] p : points) {
            int target = (int) p[0]; String kind = (String) p[1]; Opcode from = (Opcode) p[2], to = (Opcode) p[3]; int line = (int) p[4];
            String desc = switch (kind) {
                case "경계", "부정" -> line + "행 조건 '" + SRC.get(from) + "' → '" + SRC.get(to) + "'";
                case "연산" -> line + "행 연산 '" + OPS.get(from) + "' → '" + OPS.get(to) + "'";
                default -> line + "행 반환값 → 0";
            };
            byte[] b = cf.transformClass(cf.parse(original), ClassTransform.transformingMethodBodies(
                    m -> m.methodName().equalsString("apply"),
                    CodeTransform.ofStateful(() -> new CodeTransform() {
                        int idx = 0;
                        @Override public void accept(CodeBuilder cb, CodeElement e) {
                            if (!(e instanceof Instruction ins)) { cb.with(e); return; }
                            if (idx++ != target) { cb.with(e); return; }
                            if (ins instanceof BranchInstruction bi) cb.branch(to, bi.target());
                            else if (to != null) cb.with(OperatorInstruction.of(to));
                            else { cb.pop2(); cb.lconst_0(); cb.lreturn(); }
                        }
                    })));
            out.add(new Mutant(kind + " · " + desc, b));
        }
        return out;
    }

    // ── 실행 도우미: 대상 클래스만 바꿔 끼우는 클래스 로더 ──────
    static final class SwapLoader extends ClassLoader {
        final Map<String, byte[]> defs;
        SwapLoader(Map<String, byte[]> defs) { super(QualityLab.class.getClassLoader()); this.defs = defs; }
        @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                if (defs.containsKey(name)) {                                     // shop.* 는 부모에게 묻지 않고 직접 정의
                    Class<?> c = findLoadedClass(name);
                    if (c == null) { byte[] b = defs.get(name); c = defineClass(name, b, 0, b.length); }
                    return c;
                }
                return super.loadClass(name, resolve);
            }
        }
    }
    static Map<String, byte[]> classes(List<String> names, String target, byte[] targetBytes) throws Exception {
        Map<String, byte[]> m = new HashMap<>();
        for (String n : names) m.put(n, Files.readAllBytes(W.resolve("classes/" + n.replace('.', '/') + ".class")));
        m.put(target, targetBytes);
        return m;
    }
    static Result runTests(Map<String, byte[]> defs, List<String> tests) throws Exception {
        SwapLoader l = new SwapLoader(defs);
        Class<?>[] cs = new Class<?>[tests.size()];
        for (int i = 0; i < cs.length; i++) cs[i] = l.loadClass(tests.get(i));
        return new JUnitCore().run(cs);
    }

    static void coverage(byte[] original, List<String> tests, String label) throws Exception {
        List<ProbeInfo> probes = new ArrayList<>();
        byte[] inst = instrument(original, probes);
        Probes.hits = new boolean[probes.size()];
        Result r = runTests(classes(tests, TARGET, inst), tests);
        long lines = IntStream.range(0, probes.size()).filter(i -> probes.get(i).kind().equals("line")).count();
        long linesHit = IntStream.range(0, probes.size()).filter(i -> probes.get(i).kind().equals("line") && Probes.hits[i]).count();
        long br = IntStream.range(0, probes.size()).filter(i -> probes.get(i).kind().equals("branch")).count();
        long brHit = IntStream.range(0, probes.size()).filter(i -> probes.get(i).kind().equals("branch") && Probes.hits[i]).count();
        System.out.printf("   %s: 테스트 %d개 통과 %d · 줄 %d/%d (%d%%) · 분기 %d/%d (%d%%)%n", label, r.getRunCount(), r.getRunCount() - r.getFailureCount(),
                linesHit, lines, linesHit * 100 / lines, brHit, br, brHit * 100 / br);
        for (int i = 0; i < probes.size(); i++)
            if (!Probes.hits[i]) System.out.println("      안 지나간 곳: " + probes.get(i).line() + "행 " + (probes.get(i).kind().equals("line") ? "줄" : "분기 " + probes.get(i).what()));
    }

    static void mutation(byte[] original, List<String> tests, String label) throws Exception {
        List<Mutant> ms = mutants(original);
        int killed = 0;
        List<String> survived = new ArrayList<>();
        long t = System.nanoTime();
        for (Mutant m : ms) {
            Result r = runTests(classes(tests, TARGET, m.bytes()), tests);
            if (r.getFailureCount() > 0) killed++; else survived.add(m.desc());
        }
        System.out.printf("   %s: 변종 %d개 중 죽임 %d · 살아남음 %d → 뮤테이션 점수 %d%% (%d ms)%n", label, ms.size(), killed, survived.size(),
                killed * 100 / ms.size(), (System.nanoTime() - t) / 1_000_000);
        survived.forEach(s -> System.out.println("      살아남은 변종: " + s));
    }

    public static void main(String[] a) throws Exception {
        if (Files.exists(W)) try (Stream<Path> s = Files.walk(W)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        Files.createDirectories(W);
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "javac").toString(), "-encoding", "UTF-8", "-cp", System.getProperty("java.class.path"),
                "-d", W.resolve("classes").toString(), "src/shop/Discount.java", "src/shop/DiscountTest.java", "src/shop/DiscountBoundaryTest.java").inheritIO().start();
        if (p.waitFor() != 0) throw new IllegalStateException("컴파일 실패");
        byte[] original = Files.readAllBytes(W.resolve("classes/shop/Discount.class"));
        List<String> weak = List.of("shop.DiscountTest"), strong = List.of("shop.DiscountTest", "shop.DiscountBoundaryTest");

        System.out.println("① 커버리지 — 탐침을 심은 Discount로 테스트 실행");
        coverage(original, weak, "처음 테스트 3개");
        System.out.println("\n② 뮤테이션 — 변종을 하나씩 만들어 같은 테스트로");
        System.out.println("   만든 변종: " + mutants(original).stream().map(Mutant::desc).toList());
        mutation(original, weak, "처음 테스트 3개");
        System.out.println("\n③ 경계값 테스트 4개를 더하면");
        coverage(original, strong, "테스트 7개");
        mutation(original, strong, "테스트 7개");
    }
}
