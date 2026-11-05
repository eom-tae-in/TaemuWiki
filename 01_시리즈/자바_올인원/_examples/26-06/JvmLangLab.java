import static java.lang.constant.ConstantDescs.CD_CallSite;
import static java.lang.constant.ConstantDescs.CD_MethodHandles_Lookup;
import static java.lang.constant.ConstantDescs.CD_MethodType;
import static java.lang.constant.ConstantDescs.CD_Object;
import static java.lang.constant.ConstantDescs.CD_String;
import static java.lang.constant.ConstantDescs.CD_int;

import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.constant.ClassDesc;
import java.lang.constant.DirectMethodHandleDesc;
import java.lang.constant.DynamicCallSiteDesc;
import java.lang.constant.MethodHandleDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.CallSite;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.MutableCallSite;
import java.lang.reflect.AccessFlag;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * 26-06 JVM 언어들 — 아주 작은 동적 타입 언어 "mini"(정수·문자열, + - *)를 직접 만들어
 * ① 트리를 따라가는 인터프리터, ② ClassFile API로 바이트코드를 만들어 숨은 클래스로 올리기(연산은 invokedynamic),
 * ③ 정적 타입 자바 람다를 비교하고, ④ invokedynamic 호출 지점이 타입을 보고 다시 연결되는 모습을 봐요.
 */
public class JvmLangLab {

    // ---------- 언어: 구문 트리와 파서 ----------

    sealed interface Node permits Num, Str, Var, Bin { }
    record Num(int v) implements Node { }
    record Str(String v) implements Node { }
    record Var() implements Node { }
    record Bin(char op, Node l, Node r) implements Node { }

    /** 아주 작은 재귀 하강 파서: expr := term (('+'|'-') term)* , term := atom ('*' atom)* , atom := 숫자 | "문자열" | x | (expr) */
    static final class Parser {
        final String s;
        int i;
        Parser(String s) { this.s = s.replace(" ", ""); }
        Node expr() {
            Node n = term();
            while (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) { char op = s.charAt(i++); n = new Bin(op, n, term()); }
            return n;
        }
        Node term() {
            Node n = atom();
            while (i < s.length() && s.charAt(i) == '*') { i++; n = new Bin('*', n, atom()); }
            return n;
        }
        Node atom() {
            char c = s.charAt(i);
            if (c == '(') { i++; Node n = expr(); i++; return n; }
            if (c == 'x') { i++; return new Var(); }
            if (c == '"') { int end = s.indexOf('"', i + 1); String v = s.substring(i + 1, end); i = end + 1; return new Str(v); }
            int start = i;
            while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            return new Num(Integer.parseInt(s.substring(start, i)));
        }
    }

    // ---------- ① 인터프리터: 매번 트리를 따라가며 타입을 확인 ----------

    static Object eval(Node n, Object x) {
        return switch (n) {
            case Num(int v) -> v;
            case Str(String v) -> v;
            case Var() -> x;
            case Bin(char op, Node l, Node r) -> dynamicOp(op, eval(l, x), eval(r, x));
        };
    }

    static Object dynamicOp(char op, Object a, Object b) {
        if (a instanceof Integer p && b instanceof Integer q) {
            return switch (op) { case '+' -> p + q; case '-' -> p - q; default -> p * q; };
        }
        if (op == '+' && (a instanceof String || b instanceof String)) return String.valueOf(a) + b;
        throw new IllegalArgumentException("'" + op + "'는 " + a.getClass().getSimpleName() + "와 " + b.getClass().getSimpleName() + "에 쓸 수 없어요");
    }

    // ---------- ② 컴파일러: 바이트코드를 만들어 숨은 클래스로 정의 ----------

    static final ClassDesc LAB = ClassDesc.of("JvmLangLab");
    static final DirectMethodHandleDesc BSM = MethodHandleDesc.ofMethod(DirectMethodHandleDesc.Kind.STATIC, LAB, "bootstrap",
            MethodTypeDesc.of(CD_CallSite, CD_MethodHandles_Lookup, CD_String, CD_MethodType));
    static final MethodTypeDesc BIN = MethodTypeDesc.of(CD_Object, CD_Object, CD_Object);
    static final ClassDesc CD_INTEGER = ClassDesc.of("java.lang.Integer");

    @SuppressWarnings("unchecked")
    static Function<Object, Object> compile(String source) throws Throwable {
        Node tree = new Parser(source).expr();
        byte[] bytes = ClassFile.of().build(ClassDesc.of("MiniFn"), cb -> cb
                .withFlags(AccessFlag.PUBLIC, AccessFlag.FINAL, AccessFlag.SUPER)
                .withSuperclass(CD_Object)
                .withInterfaceSymbols(ClassDesc.of("java.util.function.Function"))
                .withMethodBody("<init>", MethodTypeDesc.of(java.lang.constant.ConstantDescs.CD_void), ClassFile.ACC_PUBLIC, code -> code
                        .aload(0).invokespecial(CD_Object, "<init>", MethodTypeDesc.of(java.lang.constant.ConstantDescs.CD_void)).return_())
                .withMethodBody("apply", MethodTypeDesc.of(CD_Object, CD_Object), ClassFile.ACC_PUBLIC, code -> {
                    emit(code, tree);
                    code.areturn();
                }));
        lastClassBytes = bytes.length;
        MethodHandles.Lookup hidden = MethodHandles.lookup().defineHiddenClass(bytes, true);
        return (Function<Object, Object>) hidden.findConstructor(hidden.lookupClass(), MethodType.methodType(void.class)).invoke();
    }

    static int lastClassBytes;

    static void emit(CodeBuilder code, Node n) {
        switch (n) {
            case Num(int v) -> code.ldc(v).invokestatic(CD_INTEGER, "valueOf", MethodTypeDesc.of(CD_INTEGER, CD_int));
            case Str(String v) -> code.ldc(v);
            case Var() -> code.aload(1);
            case Bin(char op, Node l, Node r) -> {
                emit(code, l);
                emit(code, r);
                String name = switch (op) { case '+' -> "add"; case '-' -> "sub"; default -> "mul"; };
                code.invokedynamic(DynamicCallSiteDesc.of(BSM, name, BIN));   // 무엇을 부를지는 실행 중에 정해요
            }
        }
    }

    // ---------- invokedynamic 부트스트랩: 타입을 보고 연결(인라인 캐시) ----------

    static final AtomicInteger LINKS = new AtomicInteger();
    static final List<String> LINK_LOG = new ArrayList<>();
    static final MethodHandle FALLBACK, BOTH_INT, ANY_STRING, GENERIC;
    static final MethodHandles.Lookup L = MethodHandles.lookup();

    static {
        try {
            MethodType bin = MethodType.methodType(Object.class, Object.class, Object.class);
            FALLBACK = L.findStatic(JvmLangLab.class, "fallback", bin.insertParameterTypes(0, InlineCache.class));
            BOTH_INT = L.findStatic(JvmLangLab.class, "bothInt", MethodType.methodType(boolean.class, Object.class, Object.class));
            ANY_STRING = L.findStatic(JvmLangLab.class, "anyString", MethodType.methodType(boolean.class, Object.class, Object.class));
            GENERIC = L.findStatic(JvmLangLab.class, "generic", bin.insertParameterTypes(0, char.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    public static CallSite bootstrap(MethodHandles.Lookup caller, String name, MethodType type) {
        InlineCache cs = new InlineCache(name, type);
        cs.setTarget(FALLBACK.bindTo(cs).asType(type));
        return cs;
    }

    static final class InlineCache extends MutableCallSite {
        final String op;
        int depth;
        InlineCache(String op, MethodType type) { super(type); this.op = op; }
        char opChar() { return switch (op) { case "add" -> '+'; case "sub" -> '-'; default -> '*'; }; }
    }

    /** 처음 보는 타입 조합이면 여기로 와요: 그 타입 전용 경로를 만들어 앞에 붙이고(가드), 너무 많아지면 범용으로. */
    static Object fallback(InlineCache cs, Object a, Object b) throws Throwable {
        LINKS.incrementAndGet();
        MethodHandle target;
        String kind;
        if (++cs.depth > 2) {
            target = MethodHandles.insertArguments(GENERIC, 0, cs.opChar());
            kind = "범용(타입마다 검사)";
        } else if (a instanceof Integer && b instanceof Integer) {
            MethodHandle fast = L.findStatic(JvmLangLab.class, "int_" + cs.op, MethodType.methodType(Object.class, Object.class, Object.class));
            target = MethodHandles.guardWithTest(BOTH_INT, fast, cs.getTarget());
            kind = "정수 전용";
        } else {
            target = MethodHandles.guardWithTest(ANY_STRING, MethodHandles.insertArguments(GENERIC, 0, cs.opChar()), cs.getTarget());
            kind = "문자열 포함";
        }
        LINK_LOG.add(cs.op + "→" + kind);
        cs.setTarget(target);
        return target.invoke(a, b);
    }

    static boolean bothInt(Object a, Object b) { return a instanceof Integer && b instanceof Integer; }
    static boolean anyString(Object a, Object b) { return a instanceof String || b instanceof String; }
    static Object int_add(Object a, Object b) { return (Integer) a + (Integer) b; }
    static Object int_sub(Object a, Object b) { return (Integer) a - (Integer) b; }
    static Object int_mul(Object a, Object b) { return (Integer) a * (Integer) b; }
    static Object generic(char op, Object a, Object b) { return dynamicOp(op, a, b); }

    // ---------- 실험 ----------

    public static void main(String[] args) throws Throwable {
        String src = "x * x + 3 * x - 7";
        System.out.println("① 같은 식 \"" + src + "\"을 세 가지로 실행 — 결과");
        Node tree = new Parser(src).expr();
        Function<Object, Object> compiled = compile(src);
        Function<Object, Object> javaLambda = o -> { int x = (Integer) o; return x * x + 3 * x - 7; };
        System.out.println("  인터프리터 f(5) = " + eval(tree, 5) + " | 컴파일 f(5) = " + compiled.apply(5) + " | 자바 람다 f(5) = " + javaLambda.apply(5));
        Class<?> k = compiled.getClass();
        System.out.println("  컴파일된 클래스: 이름 " + k.getName().replaceAll("0x[0-9a-f]+", "0x…") + " | 숨은 클래스? " + k.isHidden()
                + " | 바이트코드 " + lastClassBytes + "바이트 | Class.forName으로 찾기? " + findable(k.getName()));
        System.out.println("  첫 호출에서 연결된 호출 지점 " + LINKS.get() + "개 " + LINK_LOG);
        System.out.println();

        System.out.println("② 속도 — x = 0 … 999,999로 100만 번 호출, 5라운드 중 최솟값(라운드 사이 JIT 예열)");
        bench("인터프리터(트리 따라가기, 매번 타입 검사)", x -> eval(tree, x));
        bench("컴파일(바이트코드 + invokedynamic 인라인 캐시)", compiled);
        bench("정적 타입 자바 람다(컴파일할 때 타입이 정해짐)", javaLambda);
        benchPrimitive("정적 타입 + 원시 int(박싱 없음)", x -> x * x + 3 * x - 7);
        System.out.println();

        System.out.println("③ 동적 타입 — \"x + 1\"을 정수, 문자열, 다시 정수로 부르면 호출 지점이 다시 연결돼요");
        LINKS.set(0);
        LINK_LOG.clear();
        Function<Object, Object> plus = compile("x + 1");
        for (Object arg : new Object[] {5, "v", 7, "w", 2.5}) {
            Object r;
            try {
                r = plus.apply(arg);
            } catch (RuntimeException e) {
                r = e.getClass().getSimpleName();
            }
            System.out.println("  f(" + (arg instanceof String ? "\"" + arg + "\"" : arg) + ") = " + r + " | 지금까지 연결 " + LINKS.get() + "번 " + LINK_LOG);
        }
        System.out.println("  인터프리터로 \"x * \\\"a\\\"\"(5) → " + tryEval("x * \"a\"", 5));
    }

    static String tryEval(String src, Object x) {
        try {
            return String.valueOf(eval(new Parser(src).expr(), x));
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }

    static boolean findable(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    static long sink;

    static void benchPrimitive(String label, java.util.function.IntUnaryOperator f) {
        double best = Double.MAX_VALUE;
        for (int round = 0; round < 5; round++) {
            long t0 = System.nanoTime();
            long sum = 0;
            for (int x = 0; x < 1_000_000; x++) sum += f.applyAsInt(x);
            long t = System.nanoTime() - t0;
            sink += sum;
            best = Math.min(best, t / 1_000_000.0);
        }
        System.out.printf("  %-44s %7.2f ns/호출%n", label, best);
    }

    static void bench(String label, Function<Object, Object> f) {
        double best = Double.MAX_VALUE;
        for (int round = 0; round < 5; round++) {
            long t0 = System.nanoTime();
            long sum = 0;
            for (int x = 0; x < 1_000_000; x++) sum += (Integer) f.apply(x);
            long t = System.nanoTime() - t0;
            sink += sum;
            best = Math.min(best, t / 1_000_000.0);
        }
        System.out.printf("  %-44s %7.2f ns/호출%n", label, best);
    }
}
