import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.management.*;
import java.lang.reflect.AccessFlag;
import java.nio.file.*;
import java.util.*;

/**
 * 15-13 Metaspace와 PermGen의 역사 — 클래스 하나의 메타데이터 크기, Metadata GC Threshold,
 * 언로딩 뒤 메모리 반환(탄력적 Metaspace), Compressed Class Space, 사라진 PermGen 옵션, jcmd VM.metaspace.
 *   javac -d out MetaDemo.java && java -Dstdout.encoding=UTF-8 -cp out MetaDemo
 */
public class MetaDemo {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    /** 정적 메서드 m개, 필드 하나를 가진 클래스 바이트 */
    static byte[] gen(String name, int methods) {
        return ClassFile.of().build(ClassDesc.of(name), cb -> {
            cb.withFlags(AccessFlag.PUBLIC);
            cb.withField("v", ClassDesc.ofDescriptor("I"), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC);
            for (int m = 0; m < methods; m++) {
                int k = m;
                cb.withMethodBody("m" + m, MethodTypeDesc.ofDescriptor("(I)I"), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                        code -> code.iload(0).ldc(k * 31 + 7).imul().ldc(k).iadd().ireturn());
            }
        });
    }
    static class Gen extends ClassLoader {
        static { registerAsParallelCapable(); }
        final int methods;
        Gen(int methods) { super(MetaDemo.class.getClassLoader()); this.methods = methods; }
        @Override protected Class<?> findClass(String n) { byte[] b = gen(n, methods); return defineClass(n, b, 0, b.length); }
    }
    static List<Gen> loadBatch(int loaders, int perLoader, int methods) throws Exception {
        List<Gen> keep = new ArrayList<>();
        for (int l = 0; l < loaders; l++) { Gen g = new Gen(methods); for (int i = 0; i < perLoader; i++) g.loadClass("C" + i); keep.add(g); }
        return keep;
    }
    static MemoryUsage pool(String name) { for (MemoryPoolMXBean p : ManagementFactory.getMemoryPoolMXBeans()) if (p.getName().equals(name)) return p.getUsage(); return null; }
    static double mib(long b) { return b / 1048576.0; }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        perClass();
        threshold();
        elastic();
        ccs();
        permgen();
        jcmd();
    }

    // ───────────── ① 클래스 하나의 메타데이터 ─────────────
    static void perClass() throws Exception {
        System.out.println("① 클래스 2,000개를 올릴 때 늘어난 양 (메서드 수별, 이 JVM)");
        for (int m : new int[] { 1, 10, 50 }) {
            System.gc();
            long n0 = pool("Metaspace").getUsed(), c0 = pool("Compressed Class Space").getUsed();
            List<Gen> keep = loadBatch(1, 2000, m);
            long n1 = pool("Metaspace").getUsed(), c1 = pool("Compressed Class Space").getUsed();
            System.out.printf("   메서드 %2d개짜리 → Metaspace 전체 %+6.2f MiB (클래스당 %,6d B) · 그중 Compressed Class Space %+5.2f MiB (클래스당 %,4d B)%n",
                    m, mib(n1 - n0), (n1 - n0) / 2000, mib(c1 - c0), (c1 - c0) / 2000);
            keep.clear();
        }
    }

    // ───────────── ② Metadata GC Threshold ─────────────
    static void threshold() throws Exception {
        System.out.println("② 버릴 로더에 클래스를 계속 올리면 — GC 원인 'Metadata GC Threshold' (새 JVM, -Xlog:gc)");
        Path log = Files.createTempFile("gc", ".log");
        List<String> res = run(JAVA, "-Xlog:gc:file=" + log, "-cp", cp(), "MetaDemo", "churn");   // GC 로그는 파일로 따로
        List<String> out = Files.readAllLines(log);
        long meta = out.stream().filter(l -> l.contains("Metadata GC Threshold")).count();
        long all = out.stream().filter(l -> l.matches(".*GC\\(\\d+\\) Pause.*")).count();
        System.out.println("   GC " + all + "번 중 'Metadata GC Threshold' " + meta + "번 · 예: " + out.stream().filter(l -> l.contains("Metadata GC Threshold")).findFirst().orElse("-").replaceAll("^\\[[^]]*\\]\\[[^]]*\\]\\[[^]]*\\] ?", ""));
        res.stream().filter(l -> l.startsWith("결과")).forEach(l -> System.out.println("   " + l));
    }

    // ───────────── ③ 언로딩 뒤 메모리 반환 ─────────────
    static void elastic() throws Exception {
        System.out.println("③ 클래스 4만 개를 올렸다가 버리면 — 확보(committed)한 메모리가 돌아오나 (새 JVM)");
        for (String l : run(JAVA, "-cp", cp(), "MetaDemo", "elastic")) System.out.println("   " + l);
    }

    // ───────────── ④ Compressed Class Space ─────────────
    static void ccs() throws Exception {
        System.out.println("④ -XX:CompressedClassSpaceSize=8m 에서 클래스를 계속 올리면 (새 JVM)");
        for (String l : run(JAVA, "-XX:CompressedClassSpaceSize=8m", "-cp", cp(), "MetaDemo", "ccs")) System.out.println("   " + l);
    }

    // ───────────── ⑤ 사라진 PermGen 옵션 ─────────────
    static void permgen() throws Exception {
        System.out.println("⑤ 자바 7 시절 옵션 -XX:MaxPermSize=256m 으로 띄우면");
        String j21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/java";
        for (String j : new String[] { JAVA, j21 }) {
            if (!Files.exists(Path.of(j))) continue;
            List<String> out = run(j, "-XX:MaxPermSize=256m", "-version");
            String ver = out.stream().filter(l -> l.contains("version")).findFirst().orElse("");
            String warn = out.stream().filter(l -> l.contains("PermSize") || l.contains("Error")).findFirst().orElse("(경고 없음)");
            System.out.println("   " + (j.contains("21") ? "JDK 21" : "JDK 25") + " → " + warn + (ver.isEmpty() ? "  [시작 실패]" : "  [시작함]"));
        }
    }

    // ───────────── ⑥ jcmd VM.metaspace ─────────────
    static void jcmd() throws Exception {
        System.out.println("⑥ jcmd <pid> VM.metaspace 요약 (클래스 3,000개를 올려 둔 JVM)");
        Process p = new ProcessBuilder(JAVA, "-cp", cp(), "MetaDemo", "target").redirectErrorStream(true).start();
        var in = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
        for (String l; (l = in.readLine()) != null; ) if (l.startsWith("READY")) break;
        Process j = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "jcmd").toString(), "" + p.pid(), "VM.metaspace").redirectErrorStream(true).start();
        List<String> out = new String(j.getInputStream().readAllBytes()).lines().toList(); j.waitFor();
        p.destroyForcibly();
        boolean on = false; int shown = 0;
        for (String l : out) {
            if (l.startsWith("Total Usage") || l.startsWith("Virtual space")) { on = true; System.out.println("   " + l); continue; }
            if (on && !l.isBlank() && shown < 12) { System.out.println("   " + l); shown++; }
            if (l.isBlank()) on = false;
        }
    }

    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "churn" -> {
                long peak = 0;
                for (int r = 0; r < 30; r++) { loadBatch(1, 2000, 10); peak = Math.max(peak, pool("Metaspace").getCommitted()); }
                System.out.printf("결과: 클래스 %,d개를 버릴 로더로 · Metaspace 확보 최대 %.1f MiB · 내려간 클래스 %,d개%n", 30 * 2000, mib(peak), ManagementFactory.getClassLoadingMXBean().getUnloadedClassCount());
            }
            case "elastic" -> {
                MemoryUsage u0 = pool("Metaspace");
                List<Gen> keep = loadBatch(20, 2000, 10);
                MemoryUsage u1 = pool("Metaspace");
                keep.clear(); keep = null;
                for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(100); }
                MemoryUsage u2 = pool("Metaspace");
                System.out.printf("시작     사용 %6.1f MiB · 확보 %6.1f MiB%n", mib(u0.getUsed()), mib(u0.getCommitted()));
                System.out.printf("4만 개   사용 %6.1f MiB · 확보 %6.1f MiB%n", mib(u1.getUsed()), mib(u1.getCommitted()));
                System.out.printf("버린 뒤  사용 %6.1f MiB · 확보 %6.1f MiB  (내려간 클래스 %,d개)%n", mib(u2.getUsed()), mib(u2.getCommitted()), ManagementFactory.getClassLoadingMXBean().getUnloadedClassCount());
            }
            case "ccs" -> {
                List<Gen> keep = new ArrayList<>(); int n = 0;
                try { while (true) { Gen g = new Gen(1); keep.add(g); for (int i = 0; i < 1000; i++) { g.loadClass("C" + i); n++; } } }
                catch (OutOfMemoryError e) { System.out.print("→ "); System.out.print(e); System.out.print(" (클래스 "); System.out.print(n); System.out.println("개)"); }
            }
            case "target" -> { List<Gen> keep = loadBatch(3, 1000, 10); System.out.println("READY " + keep.size()); Thread.sleep(60_000); }
        }
    }

    static String cp() { return System.getProperty("java.class.path"); }
    static List<String> run(String... cmd) throws Exception {
        List<String> c = new ArrayList<>(List.of(cmd)); c.add(1, "-Dstdout.encoding=UTF-8");
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
}
