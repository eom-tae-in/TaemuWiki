import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.nio.file.*;
import java.util.*;
import javax.tools.*;

/**
 * 15-09 클래스 로더 계층과 부모 위임 — 세 로더와 모듈, 부모 먼저 vs 자식 먼저, 같은 이름 다른 클래스,
 * 가시성, java.* 보호, SPI와 스레드 컨텍스트 로더, 이름 있는 로더와 스택 트레이스, 위임 비용.
 *   javac -d out LoaderDemo.java && java -Dstdout.encoding=UTF-8 -cp out LoaderDemo
 */
public class LoaderDemo {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] a) throws Exception {
        hierarchy();
        Path work = Files.createTempDirectory("loaders");
        isolation(work);
        flags(work);
    }

    static String name(ClassLoader l) { return l == null ? "bootstrap(null)" : l.getName() == null ? l.getClass().getSimpleName() : l.getName(); }

    // ───────────── ① 세 로더와 모듈 ─────────────
    static void hierarchy() throws Exception {
        System.out.println("① 내장 로더 세 개 — 누가 무엇을 맡나");
        for (Class<?> c : new Class<?>[] { String.class, java.util.logging.Logger.class, java.sql.Connection.class, java.net.http.HttpClient.class, LoaderDemo.class })
            System.out.printf("   %-28s → %s%n", c.getName(), name(c.getClassLoader()));
        StringBuilder chain = new StringBuilder("   부모 사슬: ");
        for (ClassLoader l = LoaderDemo.class.getClassLoader(); ; l = l.getParent()) { chain.append(name(l)); if (l == null) break; chain.append(" → "); }
        System.out.println(chain);
        Map<String, List<String>> m = new TreeMap<>();
        for (Module mod : ModuleLayer.boot().modules()) m.computeIfAbsent(name(mod.getClassLoader()), k -> new ArrayList<>()).add(mod.getName());
        m.forEach((k, v) -> { Collections.sort(v); System.out.printf("   %-16s 모듈 %2d개: %s …%n", k, v.size(), String.join(", ", v.subList(0, Math.min(4, v.size())))); });
        ClassLoader p = ClassLoader.getPlatformClassLoader();
        Class<?> javac = p.loadClass("com.sun.tools.javac.Main");
        System.out.println("   platform.loadClass(\"com.sun.tools.javac.Main\") → 정의한 로더: " + name(javac.getClassLoader()) + "  (부모가 자식에게 넘김!)");
    }

    // ───────────── ②~⑧ 격리 실험 — 별도 JVM에서 ─────────────
    static final String HOST = """
            import java.net.*; import java.nio.file.*; import java.util.*;
            public class Host {
                static String name(ClassLoader l) { return l == null ? "bootstrap(null)" : l.getName(); }
                /** 자식 먼저: java.*와 공용 API(Api)만 부모에게, 나머지는 자기 폴더부터 */
                static class ChildFirst extends URLClassLoader {
                    static { registerAsParallelCapable(); }
                    final boolean guard;
                    ChildFirst(String n, URL u, boolean guard) { super(n, new URL[] { u }, ClassLoader.getSystemClassLoader()); this.guard = guard; }
                    @Override protected Class<?> loadClass(String cn, boolean resolve) throws ClassNotFoundException {
                        synchronized (getClassLoadingLock(cn)) {
                            Class<?> c = findLoadedClass(cn);
                            if (c == null && !(guard && (cn.startsWith("java.") || cn.equals("Api")))) {
                                try { c = findClass(cn); } catch (ClassNotFoundException e) { }
                            }
                            if (c == null) c = super.loadClass(cn, false);
                            if (resolve) resolveClass(c);
                            return c;
                        }
                    }
                }
                static Object call(Class<?> c, String m) throws Exception { return c.getMethod(m).invoke(null); }
                public static void main(String[] a) throws Exception {
                    URL A = Path.of(a[0]).toUri().toURL(), B = Path.of(a[1]).toUri().toURL(), EVIL = Path.of(a[2]).toUri().toURL();
                    ClassLoader app = ClassLoader.getSystemClassLoader();

                    System.out.println("② 부모 먼저(표준) vs 자식 먼저 — 앱 클래스패스와 플러그인 폴더에 모두 Lib가 있을 때");
                    URLClassLoader pf = new URLClassLoader("parent-first", new URL[] { A }, app);
                    ChildFirst wa = new ChildFirst("webapp-A", A, true), wb = new ChildFirst("webapp-B", B, true);
                    Class<?> lp = pf.loadClass("Lib"), la = wa.loadClass("Lib"), lb = wb.loadClass("Lib");
                    for (Class<?> c : List.of(lp, la, lb))
                        System.out.printf("   %-13s.loadClass(\\"Lib\\") → 버전 %s, 정의한 로더 %s%n", ((ClassLoader) (c == lp ? pf : c == la ? wa : wb)).getName(), call(c, "version"), name(c.getClassLoader()));

                    System.out.println("③ 이름은 같아도 다른 클래스");
                    System.out.println("   Lib(webapp-A) == Lib(webapp-B) ? " + (la == lb) + " · == Lib(app) ? " + (la == Lib.class));
                    call(la, "inc"); call(la, "inc"); call(lb, "inc");
                    System.out.println("   static 카운터: webapp-A " + call(la, "count") + " · webapp-B " + call(lb, "count") + " · app " + Lib.count);
                    Object fromA = la.getConstructor().newInstance();
                    try { Lib l = (Lib) fromA; System.out.println(l); }
                    catch (ClassCastException e) { System.out.println("   (Lib) webapp-A의 객체 → " + e.getMessage()); }

                    System.out.println("④ 가시성 — 자식은 부모를 보지만, 부모는 자식을 못 본다");
                    Class<?> plugin = wa.loadClass("PluginA");
                    Api api = (Api) plugin.getConstructor().newInstance();
                    System.out.println("   webapp-A의 PluginA를 Api(app)로 받아 호출 → " + api.hello() + " · Api의 로더 " + name(plugin.getInterfaces()[0].getClassLoader()));
                    try { Class.forName("PluginA"); } catch (ClassNotFoundException e) { System.out.println("   app에서 Class.forName(\\"PluginA\\") → " + e); }

                    System.out.println("⑤ 위임을 아예 안 하는 로더로 가짜 java.lang.String 올리기");
                    try { new ChildFirst("evil", EVIL, false).loadClass("java.lang.String"); System.out.println("   올라갔다?!"); }
                    catch (Throwable e) { System.out.println("   → " + e); }

                    System.out.println("⑥ SPI — ServiceLoader는 어느 로더에서 구현체를 찾나");
                    System.out.println("   ServiceLoader.load(Api) [TCCL = app]      → " + names(ServiceLoader.load(Api.class)));
                    Thread.currentThread().setContextClassLoader(wa);
                    System.out.println("   ServiceLoader.load(Api) [TCCL = webapp-A] → " + names(ServiceLoader.load(Api.class)));
                    Thread.currentThread().setContextClassLoader(app);
                    System.out.println("   ServiceLoader.load(Api, webapp-B)         → " + names(ServiceLoader.load(Api.class, wb)));
                    System.out.println("   (java.sql.DriverManager의 로더: " + name(java.sql.DriverManager.class.getClassLoader()) + " — 드라이버는 TCCL로 찾는다)");

                    System.out.println("⑦ 이름 있는 로더는 스택 트레이스에 찍힌다");
                    try { call(la, "boom"); } catch (java.lang.reflect.InvocationTargetException e) { System.out.println("   " + e.getCause().getStackTrace()[0]); }
                    try { call(Lib.class, "boom"); } catch (java.lang.reflect.InvocationTargetException e) { System.out.println("   " + e.getCause().getStackTrace()[0] + "   ← 내장 로더는 생략"); }

                    System.out.println("⑧ 자바 9부터 앱 로더는 URLClassLoader가 아니다");
                    try { URLClassLoader u = (URLClassLoader) app; System.out.println(u); }
                    catch (ClassCastException e) { System.out.println("   (URLClassLoader) 시스템 로더 → " + e.getMessage()); }

                    System.out.println("⑨ 위임 비용 — 이미 올라온 클래스 vs 없는 클래스 (각 20만 번)");
                    for (int round = 0; round < 2; round++) {
                        long t0 = System.nanoTime(); int n = 0;
                        for (int i = 0; i < 200_000; i++) n += wa.loadClass("java.util.ArrayList").hashCode() & 1;
                        long t1 = System.nanoTime();
                        for (int i = 0; i < 200_000; i++) n += wa.loadClass("Lib").hashCode() & 1;
                        long t2 = System.nanoTime();
                        for (int i = 0; i < 200_000; i++) try { wa.loadClass("no.such.Missing" ); } catch (ClassNotFoundException e) { n++; }
                        long t3 = System.nanoTime();
                        if (round == 1) System.out.printf("   ArrayList(부모 위임) %.0f ns · Lib(이미 정의) %.0f ns · 없는 클래스 %.0f ns  (%d)%n", (t1 - t0) / 2e5, (t2 - t1) / 2e5, (t3 - t2) / 2e5, n % 2);
                    }
                }
                static List<String> names(ServiceLoader<Api> sl) { List<String> r = new ArrayList<>(); for (Api x : sl) r.add(x.getClass().getName() + "(" + name(x.getClass().getClassLoader()) + "): " + x.hello()); return r; }
            }
            """;

    static void compile(Path out, Path cp, Path... srcs) {
        List<String> args = new ArrayList<>(List.of("-encoding", "UTF-8", "-d", out.toString(), "-cp", cp.toString()));
        for (Path s : srcs) args.add(s.toString());
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, args.toArray(String[]::new)) != 0) throw new IllegalStateException("javac 실패");
    }
    static Path src(Path dir, String file, String code) throws Exception { Files.createDirectories(dir); return Files.writeString(dir.resolve(file), code); }
    static String lib(String v) {
        return "public class Lib { public static int count; public static String version() { return \"" + v + "\"; } public static int inc() { return ++count; } public static int count() { return count; } public static void boom() { throw new IllegalStateException(\"Lib " + v + "\"); } }";
    }

    static void isolation(Path w) throws Exception {
        Path app = w.resolve("app"), pa = w.resolve("pluginA"), pb = w.resolve("pluginB"), evil = w.resolve("evil");
        Path s = w.resolve("src");
        // app: Api, Lib(app), Host
        compile(app, app, src(s.resolve("app"), "Api.java", "public interface Api { String hello(); }"),
                src(s.resolve("app"), "Lib.java", lib("app")), src(s.resolve("app"), "Host.java", HOST));
        // pluginA: Lib 1.0 + PluginA(Api 구현) + 서비스 파일
        compile(pa, app, src(s.resolve("a"), "Lib.java", lib("1.0")),
                src(s.resolve("a"), "PluginA.java", "public class PluginA implements Api { public String hello() { return \"A가 쓰는 Lib \" + Lib.version(); } }"));
        Files.createDirectories(pa.resolve("META-INF/services")); Files.writeString(pa.resolve("META-INF/services/Api"), "PluginA\n");
        compile(pb, app, src(s.resolve("b"), "Lib.java", lib("2.0")),
                src(s.resolve("b"), "PluginB.java", "public class PluginB implements Api { public String hello() { return \"B가 쓰는 Lib \" + Lib.version(); } }"));
        Files.createDirectories(pb.resolve("META-INF/services")); Files.writeString(pb.resolve("META-INF/services/Api"), "PluginB\n");
        // evil: ClassFile API로 만든 가짜 java/lang/String.class
        byte[] fake = ClassFile.of().build(ClassDesc.of("java.lang.String"), cb -> cb.withFlags(AccessFlag.PUBLIC).withSuperclass(ClassDesc.of("java.lang.Object")));
        Files.createDirectories(evil.resolve("java/lang")); Files.write(evil.resolve("java/lang/String.class"), fake);
        for (String l : run(JAVA, "-cp", app.toString(), "Host", pa.toString(), pb.toString(), evil.toString())) System.out.println(l);
    }

    // ───────────── ⑩ 자바 9에서 사라진 옵션 ─────────────
    static void flags(Path w) throws Exception {
        System.out.println("⑩ 자바 8 시절 옵션으로 띄우면");
        for (String f : new String[] { "-Djava.ext.dirs=" + w, "-Xbootclasspath/p:" + w }) {
            List<String> out = run(JAVA, f, "-version");
            System.out.println("   " + f.replace(w.toString(), "/tmp/x") + " → " + out.stream().filter(l -> !l.isBlank()).limit(2).map(l -> l.replace(w.toString(), "/tmp/x")).toList());
        }
    }

    static List<String> run(String... cmd) throws Exception {
        List<String> c = new ArrayList<>(List.of(cmd)); c.add(1, "-Dstdout.encoding=UTF-8");
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
}
