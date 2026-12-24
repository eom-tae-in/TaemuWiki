import clojure.java.api.Clojure;
import clojure.lang.IFn;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import scala.collection.Seq;
import scala.jdk.javaapi.CollectionConverters;

/** 26-06 ④~⑦ 진짜 Kotlin · Scala · Groovy · Clojure: mvn -q compile exec:exec */
public class LangLab {
    static final Path OUT = Path.of("build/lang");

    public static int f(int x) { return x * x + 3 * x - 7; }
    public static long sum(int n) { long s = 0; for (int i = 0; i < n; i++) s += f(i % 1000); return s; }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(OUT);
        String cp = System.getProperty("java.class.path");
        List<Thread> ts = new ArrayList<>();                                                       // 컴파일러 셋을 나란히
        ts.add(Thread.ofPlatform().start(() -> java("org.jetbrains.kotlin.cli.jvm.K2JVMCompiler", "-no-stdlib", "-no-reflect", "-nowarn", "-cp", cp, "-d", OUT.toString(), "lang/poly.kt")));
        ts.add(Thread.ofPlatform().start(() -> java("dotty.tools.dotc.Main", "-classpath", cp, "-d", OUT.toString(), "lang/poly.scala")));
        ts.add(Thread.ofPlatform().start(() -> java("org.codehaus.groovy.tools.FileSystemCompiler", "-cp", cp, "-d", OUT.toString(), "lang/poly.groovy")));
        for (Thread t : ts) t.join();
        try (URLClassLoader cl = new URLClassLoader(new URL[] {OUT.toUri().toURL()}, LangLab.class.getClassLoader())) {
            Thread.currentThread().setContextClassLoader(cl);
            Clojure.var("clojure.core", "load-file").invoke("lang/poly.clj");
            bytecode();
            speed(cl);
            border(cl);
            shapes(cl);
        }
        System.exit(0);
    }

    // ④ ------------------------------------------------------------------
    static void bytecode() throws Exception {
        System.out.println("④ 같은 함수 f(x) = x * x + 3 * x - 7 이 바이트코드에서 하는 일");
        System.out.println("  자바                    " + ops("build/classes/LangLab.class", "f"));
        System.out.println("  Kotlin 2.5.0            " + ops(OUT + "/kt/PolyKt.class", "f"));
        System.out.println("  Scala 3.10.1            " + ops(OUT + "/sc/Poly$.class", "f"));
        System.out.println("  Groovy @CompileStatic   " + ops(OUT + "/gr/Poly.class", "fs"));
        System.out.println("  Groovy 6.0.2            " + ops(OUT + "/gr/Poly.class", "f"));
        Object f = Clojure.var("poly", "f").invoke(1) == null ? null : ((clojure.lang.Var) Clojure.var("poly", "f")).deref();
        System.out.println("  Clojure 1.12.8          f는 메서드가 아니라 객체: " + f.getClass().getName() + " (" + f.getClass().getSuperclass().getSimpleName() + "의 하위 클래스), 만든 로더 " + f.getClass().getClassLoader().getClass().getSimpleName());
    }

    static String ops(String file, String method) throws Exception {
        List<String> lines = run("javap", "-c", "-p", file);
        List<String> ops = new ArrayList<>();
        boolean in = false;
        for (String l : lines) {
            if (l.matches("  \\S.*\\b" + method + "\\(.*")) in = true;
            else if (in && l.isBlank()) break;
            else if (in && l.matches("\\s+\\d+: .*")) {
                String op = l.strip().split("\\s+")[1];
                if (op.matches("i(mul|add|sub)|invoke.*")) ops.add(op.startsWith("invoke") ? op + " " + l.replaceAll(".*(?:Method|InvokeDynamic) (\\S+).*", "$1").replaceAll("#\\d+:", "").replaceAll("\\(.*|:\\(.*", "") : op);
            }
        }
        return ops.stream().collect(Collectors.groupingBy(o -> o, java.util.LinkedHashMap::new, Collectors.counting())).entrySet().stream().map(e -> e.getKey() + (e.getValue() > 1 ? "×" + e.getValue() : "")).toList().toString();
    }

    // ⑤ ------------------------------------------------------------------
    interface Loop { long run(int n) throws Exception; }

    static void speed(ClassLoader cl) throws Exception {
        System.out.println("\n⑤ 그 함수를 1,000만 번 부르는 반복문 — 언어마다 자기 문법으로, 7라운드 중 최솟값");
        Object scala = cl.loadClass("sc.Poly$").getField("MODULE$").get(null);
        Method kt = cl.loadClass("kt.PolyKt").getMethod("sum", int.class), sc = scala.getClass().getMethod("sum", int.class);
        Method gr = cl.loadClass("gr.Poly").getMethod("sum", int.class), gs = cl.loadClass("gr.Poly").getMethod("sumStatic", int.class);
        IFn clj = Clojure.var("poly", "sum"), cljLong = Clojure.var("poly", "suml");
        time("자바                       ", LangLab::sum);
        time("Kotlin                     ", n -> (long) kt.invoke(null, n));
        time("Scala                      ", n -> (long) sc.invoke(scala, n));
        time("Groovy @CompileStatic      ", n -> (long) gs.invoke(null, n));
        time("Clojure (^long 타입 힌트)  ", n -> (long) cljLong.invoke(n));
        time("Clojure (힌트 없음)        ", n -> (long) clj.invoke(n));
        time("Groovy (동적)              ", n -> (long) gr.invoke(null, n));
    }

    static void time(String name, Loop l) throws Exception {
        int n = 10_000_000;
        long best = Long.MAX_VALUE, r = 0;
        for (int i = 0; i < 7; i++) { long t = System.nanoTime(); r = l.run(n); best = Math.min(best, System.nanoTime() - t); }
        System.out.printf("  %s %6.2f ns/호출 | 합계 %d%n", name, best / (double) n, r);
    }

    // ⑥ ------------------------------------------------------------------
    static void border(ClassLoader cl) throws Exception {
        System.out.println("\n⑥ 경계에서 생기는 일");
        Class<?> kt = cl.loadClass("kt.PolyKt");
        System.out.println("  자바 → Kotlin greet(null)          → " + call(kt.getMethod("greet", String.class), null, (Object) null));
        System.out.println("  Kotlin이 자바 Map의 없는 키를 String으로 → " + call(kt.getMethod("fromJava", Map.class), null, Map.of()));
        Class<?> gr = cl.loadClass("gr.Poly");
        Method add = gr.getMethod("add", Object.class);
        System.out.println("  Groovy add(5), add(\"v\"), add([1, 2]) → " + call(add, null, 5) + ", " + call(add, null, "v") + ", " + call(add, null, List.of(1, 2)) + " | add(new Object()) → " + call(add, null, new Object()));
        Object scala = cl.loadClass("sc.Poly$").getField("MODULE$").get(null);
        Object list = scala.getClass().getMethod("numbers").invoke(scala);
        System.out.println("  Scala List(1, 2, 3) → " + list.getClass().getName() + ", java.util.List인가? " + (list instanceof List) + " | asJava 뒤 → " + (CollectionConverters.asJava((Seq<?>) list) instanceof List));
        Object v = Clojure.read("[1 2 3]"), v2 = Clojure.var("clojure.core", "conj").invoke(v, 4);
        System.out.println("  Clojure [1 2 3]     → " + v.getClass().getName() + ", java.util.List인가? " + (v instanceof List) + " | (conj v 4) → " + v2 + ", 원래 것은 그대로 " + v);
    }

    static String call(Method m, Object target, Object... args) throws Exception {
        try { return String.valueOf(m.invoke(target, args)); }
        catch (InvocationTargetException e) { return e.getCause().getClass().getSimpleName() + ": " + String.valueOf(e.getCause().getMessage()).lines().findFirst().orElse(""); }
    }

    // ⑦ ------------------------------------------------------------------
    static void shapes(ClassLoader cl) throws Exception {
        System.out.println("\n⑦ 언어의 개념이 자바에서 보이는 모양");
        members("Kotlin data class User   ", cl.loadClass("kt.User"));
        members("Kotlin object Registry   ", cl.loadClass("kt.Registry"));
        for (Method m : cl.loadClass("kt.PolyKt").getDeclaredMethods()) if (m.getName().matches("load|greetAll.*")) System.out.println("  Kotlin " + (m.getName().equals("load") ? "suspend fun load(id)     " : "기본 인자 greetAll      ") + " → " + sig(m));
        try (Stream<Path> s = Files.list(OUT.resolve("kt"))) { System.out.println("  poly.kt가 만든 클래스 파일  → " + s.map(p -> p.getFileName().toString()).sorted().toList()); }
        members("Scala trait Greeter      ", cl.loadClass("sc.Greeter"));
        members("Scala case class User    ", cl.loadClass("sc.User"));
    }

    static void members(String name, Class<?> c) {
        TreeMap<String, Integer> m = new TreeMap<>();
        for (Method x : c.getDeclaredMethods()) if (!x.isSynthetic()) m.merge((x.isDefault() ? "default " : java.lang.reflect.Modifier.isStatic(x.getModifiers()) ? "static " : "") + x.getName(), 1, Integer::sum);
        String fields = Arrays.stream(c.getDeclaredFields()).filter(f -> java.lang.reflect.Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()).map(f -> f.getName()).toList().toString();
        System.out.println("  " + name + " → " + (c.isInterface() ? "인터페이스 " : "") + m.keySet() + (fields.equals("[]") ? "" : ", 정적 필드 " + fields));
    }

    static String sig(Method m) { return m.getReturnType().getSimpleName() + " " + m.getName() + Arrays.stream(m.getParameterTypes()).map(Class::getSimpleName).toList().toString().replace('[', '(').replace(']', ')'); }

    // 도우미 --------------------------------------------------------------
    static void java(String main, String... args) {
        try {
            List<String> cmd = new ArrayList<>(List.of("java", "-Xmx1g", "-cp", System.getProperty("java.class.path"), main));
            cmd.addAll(List.of(args));
            List<String> out = run(cmd.toArray(String[]::new));
            out.stream().filter(l -> l.contains("rror")).limit(5).forEach(l -> System.out.println("  [" + main + "] " + l));
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    static List<String> run(String... cmd) throws Exception {
        cmd[0] = System.getProperty("java.home") + File.separator + "bin" + File.separator + cmd[0];
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().toList();
        p.waitFor();
        return out;
    }
}
