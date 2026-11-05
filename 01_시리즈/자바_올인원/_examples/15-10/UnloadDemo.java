import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.reflect.AccessFlag;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import javax.tools.*;

/**
 * 15-10 커스텀 클래스 로더와 클래스 언로딩 — 바이트를 바꿔 올리는 로더, 핫 리로드, 언로딩 조건,
 * 클래스 로더 누수 세 가지, 숨은 클래스의 개별 언로딩.
 *   javac -d out UnloadDemo.java && java -Dstdout.encoding=UTF-8 -cp out UnloadDemo
 */
public class UnloadDemo {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] a) throws Exception {
        Path w = Files.createTempDirectory("unload");
        xorLoader(w);
        hotReload(w);
        leaks(w);
    }

    static void compile(Path out, String cp, Path... srcs) {
        List<String> args = new ArrayList<>(List.of("-encoding", "UTF-8", "-d", out.toString(), "-cp", cp));
        for (Path s : srcs) args.add(s.toString());
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, args.toArray(String[]::new)) != 0) throw new IllegalStateException("javac 실패");
    }
    static Path src(Path dir, String file, String code) throws Exception { Files.createDirectories(dir); return Files.writeString(dir.resolve(file), code); }

    // ───────────── ① 바이트를 바꿔 올리는 로더 ─────────────
    /** .enc 파일(바이트마다 0x5A로 XOR)을 풀어서 정의하는 로더 */
    static class XorLoader extends ClassLoader {
        static { registerAsParallelCapable(); }
        final Path dir;
        XorLoader(Path dir) { super("xor", ClassLoader.getSystemClassLoader()); this.dir = dir; }
        @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
            try {
                byte[] b = Files.readAllBytes(dir.resolve(name.replace('.', '/') + ".enc"));
                for (int i = 0; i < b.length; i++) b[i] ^= 0x5A;
                return defineClass(name, b, 0, b.length);
            } catch (java.io.IOException e) { throw new ClassNotFoundException(name, e); }
        }
    }
    static void xorLoader(Path w) throws Exception {
        System.out.println("① findClass만 바꾼 로더 — 'XOR로 감춘' 클래스 파일 올리기");
        Path s = w.resolve("xor-src"), out = w.resolve("xor-out"), enc = w.resolve("xor-enc");
        compile(out, out.toString(), src(s, "Secret.java", "public class Secret { public String toString() { return \"비밀 클래스, 로더=\" + getClass().getClassLoader().getName(); } }"));
        byte[] b = Files.readAllBytes(out.resolve("Secret.class"));
        System.out.printf("   원본 첫 4바이트 %02X %02X %02X %02X", b[0], b[1], b[2], b[3]);
        for (int i = 0; i < b.length; i++) b[i] ^= 0x5A;
        Files.createDirectories(enc); Files.write(enc.resolve("Secret.enc"), b);
        System.out.printf(" → 감춘 뒤 %02X %02X %02X %02X%n", b[0], b[1], b[2], b[3]);
        Object o = new XorLoader(enc).loadClass("Secret").getConstructor().newInstance();
        System.out.println("   new XorLoader(dir).loadClass(\"Secret\") → " + o);
    }

    // ───────────── ② 핫 리로드 ─────────────
    static void hotReload(Path w) throws Exception {
        System.out.println("② 핫 리로드 — 코드가 바뀌면 새 로더로 다시 올리기");
        String code = "public class Greeter { static int calls; public String greet() { calls++; return \"%s (이 클래스의 호출 %%d번째)\".formatted(calls); } }";
        Path v1 = w.resolve("v1"), v2 = w.resolve("v2");
        compile(v1, v1.toString(), src(w.resolve("s1"), "Greeter.java", code.formatted("안녕하세요 v1")));
        compile(v2, v2.toString(), src(w.resolve("s2"), "Greeter.java", code.formatted("반가워요 v2")));
        URLClassLoader l1 = new URLClassLoader("gen-1", new URL[] { v1.toUri().toURL() }, ClassLoader.getSystemClassLoader());
        Object g1 = l1.loadClass("Greeter").getConstructor().newInstance();
        System.out.println("   gen-1 객체: " + call(g1) + " · " + call(g1));
        URLClassLoader l2 = new URLClassLoader("gen-2", new URL[] { v2.toUri().toURL() }, ClassLoader.getSystemClassLoader());
        Object g2 = l2.loadClass("Greeter").getConstructor().newInstance();
        System.out.println("   gen-2 객체: " + call(g2) + "   ← static 상태는 처음부터");
        System.out.println("   옛 gen-1 객체를 다시 부르면: " + call(g1) + "   ← 옛 객체는 옛 코드 그대로");
        System.out.println("   두 Greeter 클래스가 같나? " + (g1.getClass() == g2.getClass()));
    }
    static Object call(Object g) throws Exception { return g.getClass().getMethod("greet").invoke(g); }

    // ───────────── ③~⑤ 언로딩과 누수 — 모드마다 새 JVM ─────────────
    static final String HOST = """
            import java.lang.invoke.MethodHandles;
            import java.lang.management.*; import java.lang.ref.*; import java.nio.file.*; import java.util.*; import java.util.concurrent.*;
            public class Host {
                public static final List<Object> REGISTRY = new ArrayList<>();          // 부모(app) 쪽 static 저장소
                static final ExecutorService POOL = Executors.newFixedThreadPool(1, r -> { Thread t = new Thread(r, "pool"); t.setDaemon(true); return t; });
                static class MapLoader extends ClassLoader {
                    static { registerAsParallelCapable(); }
                    final Map<String, byte[]> bytes;
                    MapLoader(String n, Map<String, byte[]> b) { super(n, Host.class.getClassLoader()); bytes = b; }
                    @Override protected Class<?> findClass(String n) throws ClassNotFoundException {
                        byte[] b = bytes.get(n); if (b == null) throw new ClassNotFoundException(n);
                        return defineClass(n, b, 0, b.length);
                    }
                }
                static void gc() throws Exception { for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(50); } }
                static long meta() { for (MemoryPoolMXBean p : ManagementFactory.getMemoryPoolMXBeans()) if (p.getName().equals("Metaspace")) return p.getUsage().getUsed(); return -1; }
                static long heap() { return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }
                public static void main(String[] a) throws Exception {
                    String mode = a[0]; Path plugin = Path.of(a[1]);
                    Map<String, byte[]> bytes = new HashMap<>();
                    try (var s = Files.list(plugin)) { for (Path p : s.toList()) bytes.put(p.getFileName().toString().replace(".class", ""), Files.readAllBytes(p)); }
                    ClassLoadingMXBean cl = ManagementFactory.getClassLoadingMXBean();
                    if (mode.equals("hidden")) { hidden(a[2], cl); return; }
                    gc(); long u0 = cl.getUnloadedClassCount(), m0 = meta(), h0 = heap();
                    List<WeakReference<ClassLoader>> refs = new ArrayList<>();
                    for (int i = 0; i < 20; i++) {                                     // "배포" 20번
                        MapLoader l = new MapLoader("plugin-" + i, bytes);
                        for (String n : bytes.keySet()) l.loadClass(n);
                        l.loadClass("Plugin").getMethod("start", String.class, ExecutorService.class).invoke(null, mode, POOL);
                        refs.add(new WeakReference<>(l));
                    }
                    gc();
                    report(mode, refs, cl.getUnloadedClassCount() - u0, meta() - m0, heap() - h0);
                    if (mode.equals("registry")) { REGISTRY.clear(); gc(); report("  └ REGISTRY.clear() 뒤", refs, cl.getUnloadedClassCount() - u0, meta() - m0, heap() - h0); }
                    System.exit(0);                                                 // pool 모드의 데몬 아닌 스레드가 남아 있어도 끝내기
                }
                static void report(String mode, List<WeakReference<ClassLoader>> refs, long unloaded, long meta, long heap) {
                    long alive = refs.stream().filter(r -> r.get() != null).count();
                    System.out.printf("%-22s 살아 있는 로더 %2d/20 · 내려간 클래스 %4d개 · Metaspace %+6.1f MiB · 힙 %+6.1f MiB%n", mode, alive, unloaded, meta / 1048576.0, heap / 1048576.0);
                }
                static void hidden(String strong, ClassLoadingMXBean cl) throws Exception {
                    byte[] b = java.lang.classfile.ClassFile.of().build(java.lang.constant.ClassDesc.of("Probe"), cb -> cb.withFlags(java.lang.reflect.AccessFlag.PUBLIC));
                    gc(); long u0 = cl.getUnloadedClassCount(), t0 = System.nanoTime();
                    MethodHandles.Lookup lk = MethodHandles.lookup();
                    for (int i = 0; i < 5000; i++) {
                        if (strong.equals("strong")) lk.defineHiddenClass(b, false, MethodHandles.Lookup.ClassOption.STRONG);
                        else lk.defineHiddenClass(b, false);
                    }
                    long t1 = System.nanoTime();
                    gc();
                    System.out.printf("숨은 클래스 5,000개(%s) → 내려간 클래스 %4d개 · 앱 로더는 그대로 · 정의 %.1f µs/개%n", strong.equals("strong") ? "STRONG" : "기본", cl.getUnloadedClassCount() - u0, (t1 - t0) / 5000 / 1000.0);
                }
            }
            """;
    static final String PLUGIN = """
            import java.util.concurrent.ExecutorService;
            public class Plugin {
                static final byte[] BIG = new byte[1 << 20];                     // 플러그인이 static으로 쥔 1 MiB
                static final ThreadLocal<Object> TL = new ThreadLocal<>();
                public static void start(String mode, ExecutorService pool) throws Exception {
                    Plugin p = new Plugin();
                    switch (mode) {
                        case "registry" -> Host.REGISTRY.add(p);                    // 부모 쪽 static 목록에 자기를 등록
                        case "threadlocal" -> pool.submit(() -> TL.set(p)).get();    // 오래 사는 풀 스레드에 ThreadLocal 값
                        case "thread" -> {                                           // 플러그인이 띄운 스레드
                            Thread t = new Thread(() -> { try { Thread.sleep(Long.MAX_VALUE); } catch (InterruptedException e) { } }, "plugin-timer");
                            t.setDaemon(true); t.start();
                        }
                        case "pool" -> java.util.concurrent.Executors.newFixedThreadPool(1).execute(new Thread());   // JDK 클래스만(람다 없음)
                        case "pool-tccl" -> {                                        // 같은 일을 TCCL = 플러그인 로더인 스레드에서(컨테이너의 요청 스레드 흉내)
                            Thread cur = Thread.currentThread(); ClassLoader old = cur.getContextClassLoader();
                            cur.setContextClassLoader(Plugin.class.getClassLoader());
                            try { java.util.concurrent.Executors.newFixedThreadPool(1).execute(new Thread()); } finally { cur.setContextClassLoader(old); }
                        }
                        default -> { }
                    }
                }
            }
            """;
    static void leaks(Path w) throws Exception {
        System.out.println("③~⑤ 플러그인을 20번 '배포'하고 참조를 버린 뒤 GC (각각 새 JVM, 배포마다 클래스 201개)");
        Path host = w.resolve("host"), plugin = w.resolve("plugin");
        compile(host, host.toString(), src(w.resolve("hs"), "Host.java", HOST));
        compile(plugin, host.toString(), src(w.resolve("ps"), "Plugin.java", PLUGIN));
        // 배포 하나의 덩치를 키우려고 작은 클래스 200개를 ClassFile API로 만들어 함께 넣는다
        for (int i = 0; i < 200; i++) {
            String n = "Part" + i;
            byte[] b = ClassFile.of().build(ClassDesc.of(n), cb -> {
                cb.withFlags(AccessFlag.PUBLIC);
                for (int m = 0; m < 8; m++) {
                    int k = m;
                    cb.withMethodBody("m" + m, MethodTypeDesc.ofDescriptor("(I)I"), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                            code -> code.iload(0).ldc(k * 31 + 7).imul().ldc(k).iadd().ireturn());
                }
            });
            Files.write(plugin.resolve(n + ".class"), b);
        }
        for (String[] m : new String[][] { { "clean" }, { "clean", "-XX:-ClassUnloading" }, { "registry" }, { "threadlocal" }, { "thread" }, { "pool" }, { "pool-tccl" } }) {
            List<String> cmd = new ArrayList<>(List.of(JAVA, "-Xlog:disable"));
            if (m.length > 1) cmd.add(m[1]);
            cmd.addAll(List.of("-cp", host.toString(), "Host", m[0], plugin.toString()));
            for (String l : run(cmd)) System.out.println("   " + (m.length > 1 ? l.replaceFirst("clean {5}", "clean, 언로딩 끔") : l));
        }
        for (String s : new String[] { "weak", "strong" })
            for (String l : run(List.of(JAVA, "-cp", host.toString(), "Host", "hidden", plugin.toString(), s))) System.out.println("   " + l);
    }

    static List<String> run(List<String> cmd) throws Exception {
        List<String> c = new ArrayList<>(cmd); c.add(1, "-Dstdout.encoding=UTF-8");
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
}
