import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.nio.file.*;
import java.util.*;
import javax.tools.*;

/**
 * 15-06 메서드 호출 명령어 5종 — 어떤 호출이 어떤 명령이 되나, vtable·itable 길이, 디스패치 비용, 링크 오류.
 *   javac -d out InvokeDemo.java && java -Dstdout.encoding=UTF-8 -cp out InvokeDemo
 */
public class InvokeDemo {
    // ───── ① 호출 모양 모음 ─────
    interface Shape { double area(); default String name() { return "도형"; } static Shape unit() { return new Circle(1); } }
    static class Circle implements Shape {
        final double r;
        Circle(double r) { this.r = r; }
        public double area() { return 3.14159 * r * r; }
        @Override public String toString() { return "원(" + r + ")"; }
    }
    static class Animal { void speak() { } void eat() { } }
    static class Dog extends Animal { @Override void speak() { super.speak(); bark(); } private void bark() { } void fetch() { } }
    static class Puppy extends Dog { @Override void eat() { } }
    static class Fin extends Animal { final void stay() { } }
    static class WithStatic extends Animal { static void s() { } private void p() { } }
    static final class Sealed extends Animal { void roll() { } }
    static class PubAnimal { public void speak() { } public void eat() { } }
    static class PubDog extends PubAnimal { @Override public void speak() { } public void fetch() { } }

    static void calls(Dog d, Shape s, Object o, List<String> list) {
        d.speak();                 // 가상 호출
        d.fetch();
        s.area();                  // 인터페이스 호출
        s.name();                  // 인터페이스의 default 메서드
        Shape.unit();              // 인터페이스의 static 메서드
        Math.max(1, 2);            // static 메서드
        new Circle(2);             // 생성자
        o.toString();              // Object의 메서드
        list.size();               // 인터페이스 타입 변수
        new ArrayList<String>().size();  // 클래스 타입 변수
        Runnable r = () -> { };    // 람다
        r.run();
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("target")) { target(); return; }
        if (a.length > 0 && a[0].equals("bench")) { bench(a[1], Integer.parseInt(a[2])); return; }
        instructions();
        vtables();
        dispatchCost();
        linkErrors();
    }

    static void instructions() throws Exception {
        System.out.println("① 호출 모양마다 javac가 고른 명령");
        for (String cls : new String[] { "InvokeDemo", "InvokeDemo$Dog" }) {
            ClassModel cm = ClassFile.of().parse(InvokeDemo.class.getResourceAsStream("/" + cls + ".class").readAllBytes());
            for (MethodModel m : cm.methods()) {
                String mn = m.methodName().stringValue();
                if (!(cls.equals("InvokeDemo") ? mn.equals("calls") : mn.equals("speak"))) continue;
                System.out.println("   [" + cls.replace("InvokeDemo$", "") + "." + mn + "]");
                for (CodeElement e : m.code().orElseThrow()) {
                    if (e instanceof InvokeInstruction inv)
                        System.out.printf("   %-16s %s.%s%s%n", inv.opcode().name().toLowerCase(), inv.owner().asInternalName(), inv.name().stringValue(), inv.typeSymbol().descriptorString());
                    else if (e instanceof InvokeDynamicInstruction indy)
                        System.out.printf("   %-16s %s (부트스트랩 %s)%n", "invokedynamic", indy.name().stringValue(), indy.bootstrapMethod().methodName());
                }
            }
        }
    }

    // ───── ② vtable·itable 길이 (jcmd VM.classes -verbose) ─────
    static void target() throws Exception {   // 클래스를 모두 초기화하고 기다리는 대상 JVM
        new Puppy().eat(); new Fin().stay(); WithStatic.s(); new Sealed().roll(); Shape.unit().name(); new ArrayList<String>(); "".length(); new PubDog().fetch();
        System.out.println("READY");
        System.out.flush();
        Thread.sleep(60_000);
    }
    static void vtables() throws Exception {
        System.out.println("② 클래스마다 가상 메서드 표의 길이 (다른 JVM에 jcmd VM.classes -verbose)");
        Process t = new ProcessBuilder(java(), "-cp", System.getProperty("java.class.path"), "InvokeDemo", "target").redirectErrorStream(true).start();
        var rd = new java.io.BufferedReader(new java.io.InputStreamReader(t.getInputStream()));
        for (String l; (l = rd.readLine()) != null && !l.equals("READY"); ) { }
        String jcmd = Path.of(System.getProperty("java.home"), "bin", "jcmd").toString();
        Process p = new ProcessBuilder(jcmd, String.valueOf(t.pid()), "VM.classes", "-verbose").redirectErrorStream(true).start();
        List<String> lines = new String(p.getInputStream().readAllBytes()).lines().toList();
        p.waitFor();
        t.destroyForcibly();
        Map<String, String[]> lens = new LinkedHashMap<>();
        String cur = null;
        for (String l : lines) {
            if (l.matches("^\\S+ \\{0x[0-9a-f]+\\}$")) cur = l.substring(0, l.indexOf(' ')).replace('/', '.');
            else if (cur != null && l.contains("vtable length")) lens.computeIfAbsent(cur, k -> new String[2])[0] = l.replaceAll(".*vtable length\\s+(\\d+).*", "$1");
            else if (cur != null && l.contains("itable length")) lens.computeIfAbsent(cur, k -> new String[2])[1] = l.replaceAll(".*itable length\\s+(\\d+).*", "$1");
        }
        String[][] rows = {
                { "java.lang.Object", "equals·hashCode·toString·clone·finalize" },
                { "InvokeDemo$Animal", "Object의 5칸 + speak·eat" },
                { "InvokeDemo$Dog", "package-private speak 재정의(새 칸!) + fetch 새 칸 · private bark는 칸 없음" },
                { "InvokeDemo$Puppy", "package-private eat 재정의만(새 칸!)" },
                { "InvokeDemo$PubAnimal", "public speak·eat" },
                { "InvokeDemo$PubDog", "public speak 재정의(같은 칸) + fetch 새 칸" },
                { "InvokeDemo$Fin", "final stay" },
                { "InvokeDemo$WithStatic", "static s · private p" },
                { "InvokeDemo$Sealed", "final 클래스의 새 메서드 roll(칸 없음)" },
                { "InvokeDemo$Circle", "toString 재정의 + area + default name" },
                { "InvokeDemo$Shape", "인터페이스" },
                { "java.util.ArrayList", "" }, { "java.lang.String", "" } };
        for (String[] r : rows) {
            String[] v = lens.getOrDefault(r[0], new String[] { "?", "?" });
            System.out.printf("   %-20s vtable %3s칸 · itable %3s칸   %s%n", r[0].replace("InvokeDemo$", ""), v[0], v[1], r[1]);
        }
    }

    // ───── ③ 호출 지점이 보는 타입 수와 비용 ─────
    static abstract class Op { abstract int apply(int x); }
    static final class Op1 extends Op { int apply(int x) { return x + 1; } }
    static final class Op2 extends Op { int apply(int x) { return x + 2; } }
    static final class Op3 extends Op { int apply(int x) { return x + 3; } }
    static final class Op4 extends Op { int apply(int x) { return x + 4; } }
    interface IOp { int apply(int x); }
    static final class I1 implements IOp { public int apply(int x) { return x + 1; } }
    static final class I2 implements IOp { public int apply(int x) { return x + 2; } }
    static final class I3 implements IOp { public int apply(int x) { return x + 3; } }
    static final class I4 implements IOp { public int apply(int x) { return x + 4; } }
    static int runOps(Op[] ops, int n) { int s = 0; for (int i = 0; i < n; i++) s = ops[i & 1023].apply(s); return s; }
    static int runIOps(IOp[] ops, int n) { int s = 0; for (int i = 0; i < n; i++) s = ops[i & 1023].apply(s); return s; }
    static void bench(String kind, int types) {
        Op[] all = { new Op1(), new Op2(), new Op3(), new Op4() };
        IOp[] iall = { new I1(), new I2(), new I3(), new I4() };
        Op[] ops = new Op[1024]; IOp[] iops = new IOp[1024];
        int x = 0x2545F491;
        for (int i = 0; i < 1024; i++) { x ^= x << 13; x ^= x >>> 17; x ^= x << 5; int k = Math.floorMod(x, types); ops[i] = all[k]; iops[i] = iall[k]; }
        int n = 50_000_000; long best = Long.MAX_VALUE; int sink = 0;
        for (int round = 0; round < 7; round++) {
            long t0 = System.nanoTime();
            sink += kind.equals("class") ? runOps(ops, n) : runIOps(iops, n);
            best = Math.min(best, System.nanoTime() - t0);
        }
        System.out.printf("%.2f %d%n", best / (double) n, sink);
    }
    static void dispatchCost() throws Exception {
        System.out.println("③ 한 호출 지점에서 만나는 타입 수에 따른 호출 한 번의 시간 (5천만 번, 7번 중 최소, 새 JVM마다)");
        for (String kind : new String[] { "class", "interface" }) {
            StringBuilder sb = new StringBuilder();
            for (int t = 1; t <= 4; t++) {
                String r = run(java(), "-cp", System.getProperty("java.class.path"), "InvokeDemo", "bench", kind, String.valueOf(t)).get(0).split(" ")[0];
                sb.append(String.format("  타입 %d개: %5s ns", t, r));
            }
            System.out.printf("   %-26s%s%n", kind.equals("class") ? "추상 클래스(invokevirtual)" : "인터페이스(invokeinterface)", sb);
        }
    }

    // ───── ④ 따로 컴파일했을 때의 링크 오류 ─────
    static void linkErrors() throws Exception {
        System.out.println("④ 부르는 쪽은 그대로 두고 불리는 쪽만 바꿔 다시 컴파일하면");
        Path d = Files.createTempDirectory("link");
        // { 설명, 처음 Lib, 바뀐 Lib, Impl(없으면 null), Caller, Lib 파일 이름 }
        String[][] cases = {
                { "인터페이스에 추상 메서드 추가", "public interface Api { void a(); void b(); }", "public interface Api { void a(); void b(); }",
                        "public class Impl implements Api { public void a() { } public void b() { } }", "public class Caller { public static void main(String[] x) { Api api = new Impl(); api.b(); } }", "Api" },
                { "인스턴스 메서드를 static으로", "public class Lib { public void go() { System.out.println(\"go\"); } }", "public class Lib { public static void go() { System.out.println(\"go\"); } }",
                        null, "public class Caller { public static void main(String[] x) { new Lib().go(); } }", "Lib" },
                { "매개변수 타입을 int → long", "public class Lib { public static void go(int n) { } }", "public class Lib { public static void go(long n) { } }",
                        null, "public class Caller { public static void main(String[] x) { Lib.go(1); } }", "Lib" },
                { "클래스를 인터페이스로", "public class Lib { public void go() { } }", "public interface Lib { void go(); }",
                        null, "public class Caller { public static void main(String[] x) { Lib l = null; System.out.println(\"시작\"); l.go(); } }", "Lib" } };
        int k = 0;
        for (String[] c : cases) {
            Path w = Files.createDirectories(d.resolve("c" + (k++)));
            Files.writeString(w.resolve(c[5] + ".java"), c[1]);
            if (c[3] != null) Files.writeString(w.resolve("Impl.java"), c[3]);
            Files.writeString(w.resolve("Caller.java"), c[4]);
            compile(w, w.resolve(c[5] + ".java"), c[3] != null ? w.resolve("Impl.java") : null, w.resolve("Caller.java"));
            if (c[3] != null) {
                // Impl을 b()가 없던 옛 버전으로 되돌려 따로 컴파일 — "인터페이스에 메서드가 추가됐는데 구현 쪽은 옛 클래스 파일" 상황
                Files.writeString(w.resolve("Api.java"), "public interface Api { void a(); }");
                Files.writeString(w.resolve("Impl.java"), "public class Impl implements Api { public void a() { } }");
                compile(w, w.resolve("Api.java"), w.resolve("Impl.java"));
                Files.writeString(w.resolve("Api.java"), c[2]);
                compile(w, w.resolve("Api.java"));
            } else {
                Files.writeString(w.resolve(c[5] + ".java"), c[2]);
                compile(w, w.resolve(c[5] + ".java"));
            }
            List<String> out = run(java(), "-cp", w.toString(), "Caller");
            String err = out.stream().filter(l -> l.contains("Error") || l.contains("Exception")).findFirst().orElse(String.join(" | ", out));
            System.out.printf("   %-24s → %s%n", c[0], err.replace("Exception in thread \"main\" ", ""));
        }
    }
    static void compile(Path dir, Path... files) {
        List<String> args = new ArrayList<>(List.of("-encoding", "UTF-8", "-d", dir.toString(), "-cp", dir.toString()));
        for (Path f : files) if (f != null) args.add(f.toString());
        ToolProvider.getSystemJavaCompiler().run(null, null, null, args.toArray(String[]::new));
    }
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... cmd) throws Exception {
        List<String> c = new ArrayList<>(List.of(cmd)); c.add(1, "-Dstdout.encoding=UTF-8");
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
}
