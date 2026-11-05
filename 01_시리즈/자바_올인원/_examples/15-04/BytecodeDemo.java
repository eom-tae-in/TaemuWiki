import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.classfile.attribute.CodeAttribute;
import java.lang.reflect.AccessFlag;
import java.lang.constant.*;
import java.lang.invoke.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import static java.lang.constant.ConstantDescs.*;

/**
 * 15-04 바이트코드 기초 — 스택 기계를 직접 돌려 보기.
 *   javac -d out BytecodeDemo.java && java -Dstdout.encoding=UTF-8 -cp out BytecodeDemo
 */
public class BytecodeDemo {
    static int calc(int a, int b) { int c = a + b * 2; return c - 1; }
    static int narrow(byte x, byte y) { byte z = (byte) (x + y); return z; }
    static long mix(long a, double b) { return a + (long) b; }
    int inst(int a) { return a; }
    static void slots(long a, int b) { long c = a; int d = b; }

    public static void main(String[] args) throws Throwable {
        byte[] me = BytecodeDemo.class.getResourceAsStream("BytecodeDemo.class").readAllBytes();
        ClassModel cm = ClassFile.of().parse(me);
        interpret(cm);
        frames(cm);
        typed(cm);
        verify();
        census();
        huge();
    }

    // ───────────── ⑥ 바이트코드 8,000바이트의 벽 ─────────────
    static void huge() throws Exception {
        System.out.println("⑥ 같은 계산을 999번 / 1,001번 펼친 메서드 — 바이트코드 크기가 8,000바이트를 넘으면?");
        Path dir = Files.createTempDirectory("huge");
        StringBuilder src = new StringBuilder("public class HugeTest {\n");
        for (int[] spec : new int[][] { { 999, 0 }, { 1001, 1 } }) {
            src.append("  static int ").append(spec[1] == 0 ? "under" : "over").append("(int x) {");
            for (int i = 0; i < spec[0]; i++) src.append(" x = x * 31 + 7;");
            src.append(" return x; }\n");
        }
        src.append("""
                  public static void main(String[] a) {
                    for (String which : new String[] { "under", "over" }) {
                      int s = 0; long best = Long.MAX_VALUE;
                      for (int round = 0; round < 6; round++) {
                        long t0 = System.nanoTime();
                        for (int i = 0; i < 20_000; i++) s += which.equals("under") ? under(i) : over(i);
                        best = Math.min(best, System.nanoTime() - t0);
                      }
                      System.out.println("RESULT " + which + " " + best / 20_000 + " " + s);
                    }
                  }
                }
                """);
        Files.writeString(dir.resolve("HugeTest.java"), src);
        javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", dir.toString(), dir.resolve("HugeTest.java").toString());
        ClassModel cm = ClassFile.of().parse(Files.readAllBytes(dir.resolve("HugeTest.class")));
        Map<String, Integer> size = new HashMap<>();
        for (MethodModel m : cm.methods()) m.code().ifPresent(c -> size.put(m.methodName().stringValue(), ((CodeAttribute) c).codeLength()));
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Process p = new ProcessBuilder(java, "-XX:+PrintCompilation", "-cp", dir.toString(), "HugeTest").redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes()).lines().toList();
        p.waitFor();
        for (String which : new String[] { "under", "over" }) {
            String r = out.stream().filter(l -> l.startsWith("RESULT " + which)).findFirst().orElse("?");
            long comps = out.stream().filter(l -> l.contains("HugeTest::" + which + " ")).count();
            System.out.printf("   %-6s 바이트코드 %,5d바이트 · JIT 컴파일 기록 %d줄 · 호출 한 번 %,6d ns%n", which, size.get(which), comps, Long.parseLong(r.split(" ")[2]));
        }
    }

    static MethodModel method(ClassModel cm, String name) {
        return cm.methods().stream().filter(m -> m.methodName().equalsString(name)).findFirst().orElseThrow();
    }

    // ───────────── ① 장난감 인터프리터로 calc(3, 4) 실행 ─────────────
    static void interpret(ClassModel cm) {
        System.out.println("① calc(3, 4)의 진짜 바이트코드를 장난감 인터프리터로 한 줄씩 (int 명령만 지원)");
        CodeAttribute code = (CodeAttribute) method(cm, "calc").code().orElseThrow();
        int[] locals = new int[code.maxLocals()];
        locals[0] = 3; locals[1] = 4;
        Deque<Integer> stack = new ArrayDeque<>();
        int bci = 0;
        System.out.printf("   %-4s %-12s %-16s %s%n", "위치", "명령", "오퍼랜드 스택", "지역 변수 [a, b, c]");
        for (CodeElement e : code) {
            if (!(e instanceof Instruction ins)) continue;
            String text = ins.opcode().name().toLowerCase();
            switch (ins) {
                case LoadInstruction l -> stack.push(locals[l.slot()]);
                case StoreInstruction s -> locals[s.slot()] = stack.pop();
                case ConstantInstruction c -> { stack.push(((Number) c.constantValue()).intValue()); }
                case OperatorInstruction o -> {
                    int v2 = stack.pop(), v1 = stack.pop();
                    stack.push(switch (o.opcode()) { case IADD -> v1 + v2; case ISUB -> v1 - v2; case IMUL -> v1 * v2; default -> throw new IllegalStateException(text); });
                }
                case ReturnInstruction r -> text += "  → 돌려줄 값 " + stack.peek();
                default -> throw new IllegalStateException("모르는 명령 " + text);
            }
            List<Integer> view = new ArrayList<>(stack); Collections.reverse(view);
            System.out.printf("   %-4d %-12s %-16s %s%n", bci, text.length() > 12 ? text.substring(0, text.indexOf(' ')) : text, view, Arrays.toString(locals));
            if (ins instanceof ReturnInstruction) System.out.println("   → ireturn이 돌려준 값 " + stack.peek() + " · 진짜 calc(3, 4) = " + calc(3, 4) + " · max_stack " + code.maxStack() + ", max_locals " + code.maxLocals() + ", 바이트코드 " + bci + "+1바이트");
            bci += ins.sizeInBytes();
        }
    }

    // ───────────── ② 지역 변수 칸 ─────────────
    static void frames(ClassModel cm) {
        System.out.println("② 메서드마다 프레임 크기 — 지역 변수 칸(max_locals)과 스택 깊이(max_stack)");
        for (String n : new String[] { "calc", "inst", "mix", "slots" }) {
            MethodModel m = method(cm, n);
            CodeAttribute c = (CodeAttribute) m.code().orElseThrow();
            System.out.printf("   %-6s %-26s %-8s max_locals %d · max_stack %d%n", n, m.methodType().stringValue(),
                    m.flags().has(AccessFlag.STATIC) ? "static" : "인스턴스", c.maxLocals(), c.maxStack());
        }
    }

    // ───────────── ③ 타입이 박힌 명령 ─────────────
    static void typed(ClassModel cm) {
        System.out.println("③ 명령에 타입이 박혀 있어요 — byte 덧셈은? long + double은?");
        for (String n : new String[] { "narrow", "mix" }) {
            List<String> ops = new ArrayList<>();
            for (CodeElement e : method(cm, n).code().orElseThrow()) if (e instanceof Instruction i) ops.add(i.opcode().name().toLowerCase());
            System.out.println("   " + n + ": " + String.join(" ", ops));
        }
    }

    // ───────────── ④ 검증기가 막는 바이트코드 ─────────────
    static void verify() throws Throwable {
        System.out.println("④ 직접 만든 잘못된 바이트코드 — 검증기가 막아요");
        String[][] cases = { { "intAsObject", "int 1을 Object로 돌려주기 (iconst_1; areturn)" }, { "underflow", "빈 스택에서 더하기 (iadd; ireturn)" } };
        for (String[] c : cases) {
            String result;
            try {
                byte[] b = ClassFile.of(ClassFile.StackMapsOption.DROP_STACK_MAPS).build(ClassDesc.of("Bad_" + c[0]), cb -> {
                    cb.withFlags(ClassFile.ACC_PUBLIC).withSuperclass(CD_Object);
                    if (c[0].equals("intAsObject"))
                        cb.withMethodBody("m", MethodTypeDesc.of(CD_Object), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, co -> co.iconst_1().areturn());
                    else
                        cb.withMethodBody("m", MethodTypeDesc.of(CD_int), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, co -> co.iadd().ireturn());
                });
                Class<?> k = new ClassLoader() { Class<?> d() { return defineClass(null, b, 0, b.length); } }.d();
                Object r = k.getMethod("m").invoke(null);
                result = "실행됨?! " + r;
            } catch (Throwable t) {
                Throwable x = t instanceof java.lang.reflect.InvocationTargetException ? t.getCause() : t;
                String msg = String.valueOf(x.getMessage()).lines().findFirst().orElse("");
                result = x.getClass().getSimpleName() + ": " + (msg.length() > 110 ? msg.substring(0, 110) + "…" : msg);
            }
            System.out.printf("   %-44s → %s%n", c[1], result);
        }
    }

    // ───────────── ⑤ java.base의 명령 빈도 ─────────────
    static void census() throws Exception {
        System.out.println("⑤ java.base 모듈의 모든 메서드에서 명령 세기");
        FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
        Map<String, Long> freq = new HashMap<>();
        long classes = 0, methods = 0, total = 0, bytes = 0, wide = 0;
        Set<Integer> usedCodes = new TreeSet<>();
        List<Path> files;
        try (Stream<Path> s = Files.walk(jrt.getPath("/modules/java.base"))) { files = s.filter(p -> p.toString().endsWith(".class")).toList(); }
        for (Path p : files) {
            ClassModel cm = ClassFile.of().parse(Files.readAllBytes(p));
            classes++;
            for (MethodModel m : cm.methods()) {
                Optional<CodeModel> oc = m.code();
                if (oc.isEmpty()) continue;
                methods++;
                for (CodeElement e : oc.get()) if (e instanceof Instruction i) {
                    String nm = i.opcode().name().toLowerCase();
                    if (i.opcode().isWide()) { wide++; nm = nm.replaceAll("_w$", ""); }
                    freq.merge(nm, 1L, Long::sum); usedCodes.add(i.opcode().isWide() ? -1 : i.opcode().bytecode()); total++; bytes += i.sizeInBytes();
                }
            }
        }
        long used = usedCodes.stream().filter(x -> x >= 0).count();
        System.out.printf("   클래스 %,d개 · 코드가 있는 메서드 %,d개 · 명령 %,d개(%,d바이트, 명령 하나 평균 %.2f바이트) · 쓰인 명령 종류 %d가지(0x00~0xC9 중) · wide 접두어 %,d번%n",
                classes, methods, total, bytes, bytes / (double) total, used, wide);
        final long tot = total;
        String top = freq.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(12)
                .map(en -> String.format("%s %.1f%%", en.getKey(), 100.0 * en.getValue() / tot)).collect(Collectors.joining(" · "));
        System.out.println("   많이 쓰인 순: " + top);
        System.out.println("   안 쓰인 명령 예: " + Arrays.stream(Opcode.values()).map(o -> o.name().toLowerCase()).filter(n -> !freq.containsKey(n) && !n.endsWith("_w")).limit(10).toList());
    }
}
