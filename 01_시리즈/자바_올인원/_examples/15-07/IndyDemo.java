import java.lang.classfile.*;
import java.lang.constant.*;
import java.lang.invoke.*;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import static java.lang.constant.ConstantDescs.*;
import static java.lang.invoke.MethodType.methodType;

/**
 * 15-07 invokedynamic과 MethodHandle — 메서드 핸들 조합, 직접 만든 invokedynamic, 람다의 정체, 호출 비용.
 *   javac -d out IndyDemo.java && java -Dstdout.encoding=UTF-8 -cp out IndyDemo
 */
public class IndyDemo {
    public static void main(String[] a) throws Throwable {
        if (a.length > 0 && a[0].equals("first")) { first(a[1]); return; }
        handles();
        myIndy();
        lambdas();
        cost();
        firstCost();
    }

    // ───────────── ① 메서드 핸들 ─────────────
    static String greet(String who, int n) { return who + "님 " + n + "번째 방문"; }
    static boolean isVip(String who, int n) { return n >= 10; }
    static String vip(String who, int n) { return "★ " + who + "님 VIP"; }
    static void handles() throws Throwable {
        System.out.println("① 메서드 핸들 — 메서드를 값처럼 들고, 조합하기");
        MethodHandles.Lookup L = MethodHandles.lookup();
        MethodHandle g = L.findStatic(IndyDemo.class, "greet", methodType(String.class, String.class, int.class));
        System.out.println("   g.type() = " + g.type() + " · invokeExact(\"민수\", 3) → " + (String) g.invokeExact("민수", 3));
        String wmte;
        try { Object o = g.invokeExact("민수", 3); wmte = "됨 " + o; } catch (WrongMethodTypeException e) { wmte = "WrongMethodTypeException"; }
        System.out.println("   (Object) g.invokeExact(…) → " + wmte + " · g.invoke(\"민수\", (Integer) 3) → " + g.invoke("민수", Integer.valueOf(3)));
        MethodHandle bound = MethodHandles.insertArguments(g, 0, "지은");                         // 첫 인자 고정
        MethodHandle upper = MethodHandles.filterReturnValue(g, L.findVirtual(String.class, "toUpperCase", methodType(String.class)));
        MethodHandle sel = MethodHandles.guardWithTest(L.findStatic(IndyDemo.class, "isVip", methodType(boolean.class, String.class, int.class)),
                L.findStatic(IndyDemo.class, "vip", methodType(String.class, String.class, int.class)), g);
        System.out.println("   insertArguments → " + (String) bound.invokeExact(5) + " · filterReturnValue → " + (String) upper.invokeExact("kim", 2));
        System.out.println("   guardWithTest  → " + (String) sel.invokeExact("민수", 3) + " / " + (String) sel.invokeExact("민수", 12));
        MethodHandle len = L.findVirtual(String.class, "length", methodType(int.class));
        System.out.println("   findVirtual String.length 의 type = " + len.type() + "  ← 받는 객체가 첫 매개변수로");
    }

    // ───────────── ② 직접 만든 invokedynamic ─────────────
    static int bootstrapCalls = 0;
    static MutableCallSite site;
    static String hello(String n) { return "안녕, " + n; }
    static String bye(String n) { return "잘 가, " + n; }
    public static CallSite bsm(MethodHandles.Lookup lookup, String name, MethodType type) throws Exception {
        bootstrapCalls++;
        site = new MutableCallSite(lookup.findStatic(IndyDemo.class, "hello", type));
        return site;
    }
    static void myIndy() throws Throwable {
        System.out.println("② invokedynamic을 직접 만들어 부르기 (ClassFile API)");
        DirectMethodHandleDesc bsmDesc = MethodHandleDesc.ofMethod(DirectMethodHandleDesc.Kind.STATIC, ClassDesc.of("IndyDemo"), "bsm",
                MethodTypeDesc.of(CD_CallSite, CD_MethodHandles_Lookup, CD_String, CD_MethodType));
        byte[] b = ClassFile.of().build(ClassDesc.of("IndyUser"), cb -> {
            cb.withFlags(ClassFile.ACC_PUBLIC).withSuperclass(CD_Object);
            cb.withMethodBody("call", MethodTypeDesc.of(CD_String, CD_String), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, c -> c
                    .aload(0)
                    .invokedynamic(DynamicCallSiteDesc.of(bsmDesc, "greet", MethodTypeDesc.of(CD_String, CD_String)))
                    .areturn());
        });
        Class<?> user = MethodHandles.lookup().defineClass(b);   // 같은 패키지(이름 없는 패키지)에 정의
        MethodHandle call = MethodHandles.lookup().findStatic(user, "call", methodType(String.class, String.class));
        List<String> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) out.add((String) call.invokeExact("민수"));
        out.add("[setTarget]");
        site.setTarget(MethodHandles.lookup().findStatic(IndyDemo.class, "bye", methodType(String.class, String.class)));
        for (int i = 0; i < 2; i++) out.add((String) call.invokeExact("민수"));
        System.out.println("   호출 결과: " + out);
        System.out.println("   부트스트랩 메서드가 불린 횟수: " + bootstrapCalls + " (호출 지점 하나에 처음 한 번)");
    }

    // ───────────── ③ 람다의 정체 ─────────────
    static Supplier<String> nonCapturing() { return () -> "고정"; }
    static Supplier<String> capturing(String s) { return () -> s; }
    static void lambdas() {
        System.out.println("③ 람다 객체의 정체");
        Supplier<String> a = nonCapturing(), b = nonCapturing(), c = capturing("x"), d = capturing("x");
        Runnable anon = new Runnable() { public void run() { } };
        Class<?> k = a.getClass();
        System.out.println("   람다 클래스 이름: " + k.getName() + " · isHidden " + k.isHidden() + " · isSynthetic " + k.isSynthetic());
        System.out.println("   익명 클래스 이름: " + anon.getClass().getName() + " · isHidden " + anon.getClass().isHidden());
        System.out.println("   캡처 없는 람다 두 번 → 같은 객체? " + (a == b) + " · 캡처하는 람다 두 번 → 같은 객체? " + (c == d) + " · 같은 클래스? " + (c.getClass() == d.getClass()));
        String fields = Arrays.toString(Arrays.stream(c.getClass().getDeclaredFields()).map(f -> f.getType().getSimpleName() + " " + f.getName()).toArray());
        System.out.println("   캡처하는 람다 클래스의 필드: " + fields + " · 람다 몸체 메서드: "
                + Arrays.stream(IndyDemo.class.getDeclaredMethods()).map(Method::getName).filter(n -> n.startsWith("lambda$")).sorted().toList());
    }

    // ───────────── ④ 호출 비용 ─────────────
    static int add(int x, int y) { return x + y; }
    static final MethodHandle MH_CONST;
    static MethodHandle mhVar;
    static final Method REFL;
    static final IntBinaryOperator LAMBDA = IndyDemo::add;
    static {
        try {
            MH_CONST = MethodHandles.lookup().findStatic(IndyDemo.class, "add", methodType(int.class, int.class, int.class));
            mhVar = MH_CONST;
            REFL = IndyDemo.class.getDeclaredMethod("add", int.class, int.class);
        } catch (Exception e) { throw new ExceptionInInitializerError(e); }
    }
    static void cost() throws Throwable {
        System.out.println("④ 같은 add(x, y)를 부르는 다섯 가지 방법 — 한 번에 몇 ns? (2천만 번, 5번 중 최소)");
        int n = 20_000_000;
        String[] names = { "직접 호출", "static final 메서드 핸들", "필드에 든 메서드 핸들", "람다(메서드 참조)", "리플렉션 Method.invoke" };
        for (int kind = 0; kind < 5; kind++) {
            long best = Long.MAX_VALUE; long sink = 0;
            for (int r = 0; r < 5; r++) {
                long t0 = System.nanoTime(); int s = 0;
                switch (kind) {
                    case 0 -> { for (int i = 0; i < n; i++) s = add(s, i); }
                    case 1 -> { for (int i = 0; i < n; i++) s = (int) MH_CONST.invokeExact(s, i); }
                    case 2 -> { for (int i = 0; i < n; i++) s = (int) mhVar.invokeExact(s, i); }
                    case 3 -> { for (int i = 0; i < n; i++) s = LAMBDA.applyAsInt(s, i); }
                    default -> { for (int i = 0; i < n; i++) s = (Integer) REFL.invoke(null, s, i); }
                }
                best = Math.min(best, System.nanoTime() - t0); sink += s;
            }
            System.out.printf("   %-26s %6.2f ns%s%n", names[kind], best / (double) n, sink == 42 ? "!" : "");
        }
    }

    // ───────────── ⑤ 첫 실행의 연결 비용 ─────────────
    static void first(String what) {
        long t0 = System.nanoTime();
        Object o = switch (what) {
            case "lambda" -> (Runnable) () -> { };
            case "anon" -> new Runnable() { public void run() { } };
            case "concat" -> "a" + what.length();
            default -> what + "!";
        };
        long t1 = System.nanoTime();
        Object o2 = switch (what) {
            case "lambda" -> (Supplier<String>) () -> "x";
            case "anon" -> new Supplier<String>() { public String get() { return "x"; } };
            case "concat" -> "b" + what.length();
            default -> what + "?";
        };
        long t2 = System.nanoTime();
        System.out.printf("%.2f %.3f %s%s%n", (t1 - t0) / 1e6, (t2 - t1) / 1e6, o.getClass().getSimpleName().isEmpty() ? "" : "", o2 == null ? "" : "");
    }
    static void firstCost() throws Exception {
        System.out.println("⑤ 새 JVM에서 처음 만드는 순간 (ms, 같은 종류 두 번째는 다른 호출 지점)");
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        for (String w : new String[] { "anon", "lambda", "concat" }) {
            List<Double> f = new ArrayList<>(), s = new ArrayList<>();
            for (int r = 0; r < 3; r++) {
                Process p = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"), "IndyDemo", "first", w).redirectErrorStream(true).start();
                String line = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).findFirst().orElse("0 0");
                p.waitFor();
                f.add(Double.parseDouble(line.split(" ")[0])); s.add(Double.parseDouble(line.split(" ")[1]));
            }
            Collections.sort(f); Collections.sort(s);
            System.out.printf("   %-8s 첫 번째 %6.2f ms · 두 번째(다른 지점) %6.3f ms  (3번 중 가운데)%n", w, f.get(1), s.get(1));
        }
    }
}
