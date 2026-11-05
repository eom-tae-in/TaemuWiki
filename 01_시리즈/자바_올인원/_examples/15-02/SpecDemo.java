import java.io.*;
import java.lang.classfile.*;
import java.lang.constant.*;
import java.lang.invoke.*;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import static java.lang.constant.ConstantDescs.*;

/**
 * 15-02 JVM 명세와 구현 — JLS ⊂ JVMS, 클래스 파일 버전, 같은 명세 위의 다른 선택(GC, identity hash), 구현 전용 옵션.
 *   javac -d out SpecDemo.java && java -Dstdout.encoding=UTF-8 -cp out SpecDemo
 */
public class SpecDemo {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] a) throws Throwable {
        if (a.length > 0 && a[0].equals("gcwork")) { gcWork(); return; }
        if (a.length > 0 && a[0].equals("hash")) { for (int i = 0; i < 4; i++) System.out.print(new Object().hashCode() + " "); System.out.println(); return; }
        jvmAcceptsMore();
        versions();
        gcs();
        identityHash();
        flags();
    }

    static List<String> run(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }

    // ───────────── ① 자바 언어(JLS)는 막지만 JVM(JVMS)은 받아 주는 것 ─────────────
    static void jvmAcceptsMore() throws Throwable {
        System.out.println("① 자바 언어는 거부하지만 JVM은 받아 주는 클래스 — ClassFile API(자바 24 정식)로 직접 만들기");
        byte[] bytes = ClassFile.of().build(ClassDesc.of("Weird"), cb -> {
            cb.withFlags(ClassFile.ACC_PUBLIC).withSuperclass(CD_Object);
            int ps = ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC;
            cb.withMethodBody("value", MethodTypeDesc.of(CD_int), ps, c -> c.iconst_1().ireturn());
            cb.withMethodBody("value", MethodTypeDesc.of(CD_String), ps, c -> c.ldc("one").areturn());
            cb.withMethodBody("hello world", MethodTypeDesc.of(CD_String), ps, c -> c.ldc("이름에 공백").areturn());
            ClassDesc ioe = ClassDesc.of("java.io.IOException");
            cb.withMethodBody("sneaky", MethodTypeDesc.of(CD_void), ps, c -> c.new_(ioe).dup().ldc("선언하지 않은 검사 예외")
                    .invokespecial(ioe, "<init>", MethodTypeDesc.of(CD_void, CD_String)).athrow());
        });
        Class<?> w = new ClassLoader() { Class<?> def() { return defineClass("Weird", bytes, 0, bytes.length); } }.def();
        MethodHandles.Lookup L = MethodHandles.publicLookup();
        int i = (int) L.findStatic(w, "value", MethodType.methodType(int.class)).invokeExact();
        String s = (String) L.findStatic(w, "value", MethodType.methodType(String.class)).invokeExact();
        String h = (String) L.findStatic(w, "hello world", MethodType.methodType(String.class)).invokeExact();
        String sneaky;
        try { L.findStatic(w, "sneaky", MethodType.methodType(void.class)).invokeExact(); sneaky = "없음"; }
        catch (IOException e) { sneaky = e.getClass().getSimpleName() + "(\"" + e.getMessage() + "\")"; }
        System.out.println("   value()I → " + i + " · value()Ljava/lang/String; → \"" + s + "\" · \"hello world\"() → \"" + h + "\" · sneaky() → " + sneaky);
        System.out.println("   리플렉션으로 본 메서드: " + Arrays.stream(w.getDeclaredMethods()).map(m -> m.getReturnType().getSimpleName() + " " + m.getName() + "()").sorted().toList());
        // 같은 것을 자바 소스로 쓰면?
        Path dir = Files.createTempDirectory("jls");
        Path src = dir.resolve("Weird2.java");
        Files.writeString(src, "public class Weird2 {\n  static int value() { return 1; }\n  static String value() { return \"one\"; }\n  static void sneaky() { throw new java.io.IOException(\"x\"); }\n}\n");
        DiagnosticCollector<JavaFileObject> dc = new DiagnosticCollector<>();
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        try (var fm = jc.getStandardFileManager(dc, Locale.ROOT, null)) {
            jc.getTask(null, fm, dc, List.of("-d", dir.toString()), null, fm.getJavaFileObjects(src)).call();
        }
        for (var d : dc.getDiagnostics()) System.out.println("   javac: " + d.getLineNumber() + "행 " + d.getMessage(Locale.ROOT));
    }

    // ───────────── ② 클래스 파일 버전 ─────────────
    static void versions() throws Exception {
        System.out.println("② 클래스 파일 버전 — 주 버전 = 자바 버전 + 44");
        Path dir = Files.createTempDirectory("ver");
        Files.writeString(dir.resolve("Tiny.java"), "public class Tiny { public static void main(String[] a) { System.out.println(\"Tiny가 자바 \" + System.getProperty(\"java.specification.version\") + \"에서 실행됨\"); } }");
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        Path jdk21 = Path.of("/usr/lib/jvm/java-21-openjdk-amd64/bin/java");
        for (String rel : new String[] { "8", "21", "25" }) {
            Path out = Files.createDirectories(dir.resolve("r" + rel));
            int rc = jc.run(null, null, null, "--release", rel, "-encoding", "UTF-8", "-Xlint:-options", "-d", out.toString(), dir.resolve("Tiny.java").toString());
            byte[] b = Files.readAllBytes(out.resolve("Tiny.class"));
            int major = ((b[6] & 0xFF) << 8) | (b[7] & 0xFF);
            String on25 = run(JAVA, "-Dstdout.encoding=UTF-8", "-cp", out.toString(), "Tiny").get(0);
            String on21 = Files.exists(jdk21) ? run(jdk21.toString(), "-Dstdout.encoding=UTF-8", "-cp", out.toString(), "Tiny").stream().filter(l -> l.startsWith("Tiny") || l.contains("UnsupportedClassVersionError")).findFirst().orElse("?") : "(JDK 21 없음)";
            if (on21.length() > 190) on21 = on21.substring(0, 190) + "…";
            System.out.printf("   --release %-2s → 주 버전 %d · JDK 25: %s%n                          JDK 21: %s%n", rel, major, on25, on21);
        }
    }

    // ───────────── ③ 같은 명세, 다른 GC ─────────────
    static void gcWork() {
        // 결정적인 작업: 10만 개를 살려 두는 창을 밀며 5백만 개 객체(약 400 MB)를 만들고 체크섬을 계산
        long[][] window = new long[100_000][];
        long sum = 0; int x = 0x2545F491;
        long t0 = System.nanoTime();
        for (int n = 0; n < 5_000_000; n++) {
            x ^= x << 13; x ^= x >>> 17; x ^= x << 5;
            long[] obj = new long[8];
            obj[0] = x;
            window[n % window.length] = obj;
            sum += window[(n * 7) % window.length] == null ? 0 : window[(n * 7) % window.length][0];
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;
        long cnt = 0, gms = 0; List<String> names = new ArrayList<>();
        for (GarbageCollectorMXBean g : ManagementFactory.getGarbageCollectorMXBeans()) { cnt += Math.max(0, g.getCollectionCount()); gms += Math.max(0, g.getCollectionTime()); names.add(g.getName()); }
        long osThreads;
        try (var s = Files.list(Path.of("/proc/self/task"))) { osThreads = s.count(); } catch (IOException e) { osThreads = -1; }
        System.out.printf("체크섬 %d · %,d ms · GC %d번 %d ms · 운영체제 스레드 %d개 · %s%n", sum, ms, cnt, gms, osThreads, names);
    }
    static void gcs() throws Exception {
        System.out.println("③ 같은 프로그램, 다른 GC (-Xmx256m, 5백만 개 객체 · 약 400 MB 할당) — 명세는 GC 방식을 정하지 않아요");
        String[][] opts = { { "-XX:+UseSerialGC" }, { "-XX:+UseParallelGC" }, { "-XX:+UseG1GC" }, { "-XX:+UseZGC" }, { "-XX:+UseShenandoahGC" },
                { "-XX:+UnlockExperimentalVMOptions", "-XX:+UseEpsilonGC" } };
        for (String[] o : opts) {
            List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8", "-Xmx256m", "-Xms256m"));
            cmd.addAll(List.of(o));
            cmd.addAll(List.of("-cp", System.getProperty("java.class.path"), "SpecDemo", "gcwork"));
            List<String> out = run(cmd.toArray(String[]::new));
            String line = out.stream().filter(l -> l.startsWith("체크섬") || l.contains("OutOfMemoryError")).findFirst().orElse(String.join(" | ", out));
            System.out.printf("   %-22s %s%n", o[o.length - 1], line);
        }
    }

    // ───────────── ④ identity hashCode는 구현의 선택 ─────────────
    static void identityHash() throws Exception {
        System.out.println("④ new Object().hashCode() 네 번 — 명세는 '서로 다른 객체면 되도록 다르게'만 요구, 만드는 방법은 구현 몫");
        String[][] modes = { {}, { "-XX:+UnlockExperimentalVMOptions", "-XX:hashCode=3" }, { "-XX:+UnlockExperimentalVMOptions", "-XX:hashCode=2" } };
        String[] names = { "기본(hashCode=5, 스레드별 xorshift)", "hashCode=3 (전역 순번)", "hashCode=2 (항상 1, 시험용)" };
        for (int k = 0; k < modes.length; k++) {
            List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8"));
            cmd.addAll(List.of(modes[k]));
            cmd.addAll(List.of("-cp", System.getProperty("java.class.path"), "SpecDemo", "hash"));
            System.out.printf("   %-34s %s%n", names[k], run(cmd.toArray(String[]::new)).get(0));
        }
    }

    // ───────────── ⑤ 표준 옵션 vs HotSpot 전용 옵션 ─────────────
    static void flags() throws Exception {
        System.out.println("⑤ HotSpot 전용 -XX 옵션 (java -XX:+UnlockDiagnosticVMOptions -XX:+UnlockExperimentalVMOptions -XX:+PrintFlagsFinal)");
        List<String> out = run(JAVA, "-XX:+UnlockDiagnosticVMOptions", "-XX:+UnlockExperimentalVMOptions", "-XX:+PrintFlagsFinal", "-version");
        Map<String, Integer> kinds = new TreeMap<>();
        int total = 0;
        for (String l : out) {
            int b = l.indexOf('{');
            if (b < 0 || !l.contains("=")) continue;
            String raw = l.substring(b + 1, l.indexOf('}', b));
            String kind = raw.contains("experimental") ? "experimental" : raw.contains("diagnostic") ? "diagnostic" : raw.contains("manageable") ? "manageable" : "product";
            kinds.merge(kind, 1, Integer::sum); total++;
        }
        System.out.println("   전체 " + total + "개: " + kinds);
    }
}
