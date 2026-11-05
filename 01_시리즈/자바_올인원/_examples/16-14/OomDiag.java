import java.lang.classfile.*;
import java.lang.constant.*;
import java.lang.foreign.*;
import java.lang.management.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 16-14 OutOfMemoryError 종류별 진단 — 메시지별로 어떤 메모리가 바닥났는지, 직전 GC 로그, 누가 OOM을 맞는지,
 * GC overhead, Metaspace·Compressed class space, direct buffer와 DisableExplicitGC, 스레드·네이티브 할당,
 * 힙 덤프가 남는 OOM과 안 남는 OOM.
 *   javac -d out OomDiag.java && java -Dstdout.encoding=UTF-8 -cp out OomDiag
 */
public class OomDiag {
    static final Path SCRATCH = Path.of(System.getProperty("java.io.tmpdir"), "oomdiag");
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> runRaw(List<String> cmd, Map<String, String> env) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().putAll(env);
        Process p = pb.start();
        List<String> out = new ArrayList<>(new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList());
        out.add("(종료 코드 " + p.waitFor() + ")");
        return out;
    }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        return runRaw(cmd, Map.of());
    }
    /** 가상 메모리 한도(ulimit -v, KiB)를 걸고 실행 */
    static List<String> runLimited(long vmemKiB, String... args) throws Exception {
        StringBuilder sb = new StringBuilder("ulimit -v " + vmemKiB + "; exec '" + java() + "' -Dstdout.encoding=UTF-8 -cp '" + System.getProperty("java.class.path") + "'");
        for (String a : args) sb.append(" '").append(a).append("'");
        return runRaw(List.of("bash", "-c", sb.toString()), Map.of("MALLOC_ARENA_MAX", "2"));
    }
    static void show(String title, List<String> lines) {
        System.out.println(title);
        for (String l : lines) System.out.println("   " + l);
    }
    static String first(List<String> out, String prefix) { return out.stream().filter(l -> l.startsWith(prefix)).findFirst().orElse(String.join(" / ", out)); }
    static volatile Object sink;
    static long usedMiB() { return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() >> 20; }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        heapLeakVsSpike();
        whoGetsHit();
        overhead();
        metaspace();
        direct();
        threads();
        nativeAlloc();
        dumps();
    }

    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "leak" -> leak();
            case "spike" -> spike();
            case "who" -> who();
            case "churn" -> churn();
            case "meta" -> meta();
            case "direct" -> directChild();
            case "thread" -> threadChild();
            case "native" -> nativeChild(Long.parseLong(a[1]));
            case "array" -> { int[] x = new int[Integer.MAX_VALUE]; sink = x; }
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    // ---------- ① Java heap space: 누수 vs 한 방 ----------
    static final List<byte[]> HOARD = new ArrayList<>();
    static void leak() {
        try { while (true) { HOARD.add(new byte[64 << 10]); sink = new byte[16 << 10]; } }
        catch (OutOfMemoryError e) { int n = HOARD.size(); HOARD.clear(); System.out.println("OOM: " + e.getMessage() + " · 쌓은 64 KiB 배열 " + n + "개"); }
    }
    static void spike() {
        for (int i = 0; i < 100; i++) HOARD.add(new byte[100 << 10]);   // 평소 살아 있는 양 약 10 MiB
        System.out.println("평소 살아 있는 양: 약 " + usedMiB() + " MiB");
        try { byte[] report = new byte[80 << 20]; sink = report; }       // 보고서 하나가 80 MiB를 한 번에
        catch (OutOfMemoryError e) { System.out.println("OOM: " + e.getMessage() + " · 요청한 크기 80 MiB · 그 직후 사용량 " + usedMiB() + " MiB"); }
    }
    static void heapLeakVsSpike() throws Exception {
        for (String kind : List.of("leak", "spike")) {
            // ExitOnOutOfMemoryError: OOM 순간 JVM이 끝나니, 로그의 마지막 줄들이 정확히 'OOM 직전'이에요
            List<String> out = run("-Xmx64m", "-Xlog:gc,gc+ergo", "-XX:+ExitOnOutOfMemoryError", "OomDiag", kind);
            int end = 0;
            for (int i = 0; i < out.size(); i++) if (out.get(i).startsWith("Terminating")) end = i;
            List<String> lines = new ArrayList<>();
            lines.add("OOM 직전 GC 로그:");
            List<String> before = out.subList(0, end).stream().filter(l -> l.contains("Pause") || l.contains("ergo")).toList();
            for (String g : before.subList(Math.max(0, before.size() - 5), before.size())) lines.add("  " + g.replaceAll("^\\[[^]]*\\]", ""));
            lines.add("  " + out.get(end));
            lines.add(first(run("-Xmx64m", "OomDiag", kind), "OOM"));
            show(kind.equals("leak") ? "①-1 Java heap space — 누수 (64 KiB씩 static 리스트에, -Xmx64m)" : "①-2 Java heap space — 한 방 (평소 10 MiB, 요청 하나가 80 MiB, -Xmx64m)", lines);
        }
    }

    // ---------- ② 누가 OOM을 맞나 ----------
    static void who() throws Exception {
        Map<String, String> hit = new ConcurrentHashMap<>();
        Thread.UncaughtExceptionHandler h = (t, e) -> { HOARD.clear(); hit.put(t.getName(), e.getMessage()); };
        Thread leaker = new Thread(() -> { while (true) { HOARD.add(new byte[1 << 10]); LockSupport_park(); } }, "leaker(범인)");
        Thread worker = new Thread(() -> { while (true) { sink = new byte[256 << 10]; } }, "worker(무고)");
        Thread logger = new Thread(() -> { while (true) { sink = new StringBuilder(64).append(System.nanoTime()).toString(); } }, "logger(무고)");
        for (Thread t : List.of(leaker, worker, logger)) { t.setDaemon(true); t.setUncaughtExceptionHandler(h); t.start(); }
        long s = System.nanoTime();
        while (hit.isEmpty() && System.nanoTime() - s < 60_000_000_000L) Thread.sleep(10);
        Thread.sleep(200);
        System.out.println("OOM을 맞은 스레드: " + hit.keySet());
    }
    static void LockSupport_park() { java.util.concurrent.locks.LockSupport.parkNanos(2_000); }
    static void whoGetsHit() throws Exception {
        Map<String, Integer> tally = new TreeMap<>();
        for (int i = 0; i < 5; i++) {
            String line = run("-Xmx64m", "OomDiag", "who").stream().filter(l -> l.startsWith("OOM을")).findFirst().orElse("?");
            tally.merge(line.replace("OOM을 맞은 스레드: ", ""), 1, Integer::sum);
        }
        show("② 누가 OOM을 맞나 — 범인(1 KiB씩 쌓음)과 무고한 두 스레드, 5번 실행", tally.entrySet().stream().map(e -> e.getKey() + " ← " + e.getValue() + "번").toList());
    }

    // ---------- ③ GC overhead limit exceeded ----------
    static void churn() {
        // 힙의 대부분을 살아 있는 데이터로 채우고, 작은 쓰레기를 계속 만들며 조금씩 더 쌓음
        long s = System.nanoTime();
        try {
            while (true) {
                HOARD.add(new byte[512]);
                for (int i = 0; i < 50; i++) sink = new byte[256];
            }
        } catch (OutOfMemoryError e) {
            int n = HOARD.size(); HOARD.clear();
            long gcMs = ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionTime).sum();
            System.out.printf("OOM: %s · %.1f초 · 그중 GC %.1f초 · 쌓은 512 B 배열 %,d개%n", e.getMessage(), (System.nanoTime() - s) / 1e9, gcMs / 1e3, n);
        }
    }
    static void overhead() throws Exception {
        List<String> lines = new ArrayList<>();
        for (String gc : List.of("-XX:+UseParallelGC", "-XX:+UseG1GC", "-XX:+UseSerialGC", "-XX:+UseZGC")) {
            List<String> out = run("-Xmx64m", gc, "OomDiag", "churn");
            lines.add(String.format("%-18s %s", gc.substring(8), out.stream().filter(l -> l.startsWith("OOM")).findFirst().orElse(String.join(" / ", out))));
        }
        List<String> off = run("-Xmx64m", "-XX:+UseParallelGC", "-XX:-UseGCOverheadLimit", "OomDiag", "churn");
        lines.add(String.format("%-18s %s", "Parallel, 한도 끔", off.stream().filter(l -> l.startsWith("OOM")).findFirst().orElse(String.join(" / ", off))));
        show("③ 거의 꽉 찬 힙에서 작은 쓰레기를 계속 만들며 조금씩 쌓기 (-Xmx64m)", lines);
    }

    // ---------- ④ Metaspace ----------
    static final List<ClassLoader> LOADERS = new ArrayList<>();
    static final class OneShotLoader extends ClassLoader {
        OneShotLoader() { super(OomDiag.class.getClassLoader()); }
        Class<?> define(String name, byte[] b) { return defineClass(name, b, 0, b.length); }
    }
    static byte[] genClass(String name, int methods) {
        return ClassFile.of().build(ClassDesc.of(name), cb -> {
            cb.withFlags(ClassFile.ACC_PUBLIC).withSuperclass(ConstantDescs.CD_Object);
            for (int i = 0; i < methods; i++) {
                int k = i;
                cb.withMethodBody("m" + i, MethodTypeDesc.of(ConstantDescs.CD_int), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, code -> code.loadConstant(k * 31).ireturn());
            }
        });
    }
    static void meta() {
        byte[] bytes = genClass("gen.Plugin", 30);
        int n = 0;
        try {
            while (true) {
                OneShotLoader l = new OneShotLoader();       // 플러그인을 다시 올릴 때마다 새 로더 — 옛 로더를 리스트가 붙잡음
                l.define("gen.Plugin", bytes);
                LOADERS.add(l);
                n++;
            }
        } catch (OutOfMemoryError e) {
            LOADERS.clear();
            System.out.printf("OOM: %s · 올린 클래스 %,d개 (각 메서드 30개)%n", e.getMessage(), n);
        }
    }
    static void metaspace() throws Exception {
        List<String> lines = new ArrayList<>();
        lines.add("MaxMetaspaceSize=32m          → " + first(run("-XX:MaxMetaspaceSize=32m", "OomDiag", "meta"), "OOM"));
        lines.add("CompressedClassSpaceSize=16m  → " + first(run("-XX:CompressedClassSpaceSize=16m", "OomDiag", "meta"), "OOM"));
        show("④ 클래스 로더를 붙잡은 채 같은 클래스를 계속 새로 올리기", lines);
    }

    // ---------- ⑤ direct buffer memory ----------
    static void directChild() {
        int made = 0;
        try {
            for (int i = 0; i < 1000; i++) { sink = ByteBuffer.allocateDirect(1 << 20); made++; }   // 만들고 바로 버림
            System.out.println("1 MiB 다이렉트 버퍼 1,000개를 만들고 버림 → OOM 없음");
        } catch (OutOfMemoryError e) {
            System.out.println(made + "개째 다음에 OOM: " + e.getMessage());
        }
    }
    static void direct() throws Exception {
        List<String> lines = new ArrayList<>();
        lines.add("MaxDirectMemorySize=16m                    → " + run("-XX:MaxDirectMemorySize=16m", "OomDiag", "direct").get(0));
        lines.add("MaxDirectMemorySize=16m + DisableExplicitGC → " + run("-XX:MaxDirectMemorySize=16m", "-XX:+DisableExplicitGC", "OomDiag", "direct").get(0));
        show("⑤ 다이렉트 버퍼를 만들고 바로 버리기 (힙에는 여유가 많음)", lines);
    }

    // ---------- ⑥ unable to create native thread ----------
    static void threadChild() throws Exception {
        CountDownLatch never = new CountDownLatch(1);
        int n = 0;
        try {
            while (true) {
                Thread t = new Thread(null, () -> { try { never.await(); } catch (InterruptedException e) {} }, "t" + n, 256L << 20);   // 스택 256 MiB 예약
                t.setDaemon(true);
                t.start();
                n++;
            }
        } catch (OutOfMemoryError e) {
            System.out.println(n + "개째 다음에 OOM: " + e.getMessage());
        }
    }
    static void threads() throws Exception {
        List<String> out = runLimited(3_000_000, "-Xmx64m", "-XX:CompressedClassSpaceSize=64m", "-XX:ReservedCodeCacheSize=32m", "-XX:+UseSerialGC", "OomDiag", "thread");
        show("⑥ 가상 메모리 한도(ulimit -v 약 2.9 GiB) 아래에서 스택 256 MiB짜리 스레드를 계속 만들기", out);
    }

    // ---------- ⑦ 네이티브 할당 ----------
    static void nativeChild(long mib) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment seg = arena.allocate(mib << 20);
            System.out.println(mib + " MiB 네이티브 할당 성공: " + seg.byteSize());
        } catch (OutOfMemoryError e) {
            System.out.println(mib + " MiB 네이티브 할당 → OutOfMemoryError: " + e.getMessage());
        }
    }
    static void nativeAlloc() throws Exception {
        List<String> out = runLimited(3_000_000, "-Xmx64m", "-XX:CompressedClassSpaceSize=64m", "-XX:ReservedCodeCacheSize=32m", "-XX:+UseSerialGC", "--enable-native-access=ALL-UNNAMED", "OomDiag", "native", "4096");
        show("⑦ 같은 한도 아래에서 FFM Arena로 4 GiB 네이티브 메모리 요청", out);
    }

    // ---------- ⑧ 힙 덤프가 남나 ----------
    static void dumps() throws Exception {
        Files.createDirectories(SCRATCH);
        List<String> lines = new ArrayList<>();
        String[][] cases = { { "Java heap space", "-Xmx64m", "leak" }, { "Requested array size", "-Xmx64m", "array" }, { "Metaspace", "-XX:MaxMetaspaceSize=32m", "meta" },
                { "direct buffer memory", "-XX:MaxDirectMemorySize=16m", "-XX:+DisableExplicitGC", "direct" }, { "GC overhead (Parallel)", "-Xmx64m", "-XX:+UseParallelGC", "churn" } };
        List<String[]> all = new ArrayList<>(Arrays.asList(cases));
        all.add(new String[] { "native thread (ulimit)", "-Xmx64m", "-XX:CompressedClassSpaceSize=64m", "-XX:ReservedCodeCacheSize=32m", "-XX:+UseSerialGC", "thread" });
        all.add(new String[] { "FFM 네이티브 (ulimit)", "-Xmx64m", "-XX:CompressedClassSpaceSize=64m", "-XX:ReservedCodeCacheSize=32m", "-XX:+UseSerialGC", "--enable-native-access=ALL-UNNAMED", "native4096" });
        for (String[] c : all) {
            Path dir = Files.createTempDirectory(SCRATCH, "d");
            List<String> args = new ArrayList<>(List.of("-XX:+HeapDumpOnOutOfMemoryError", "-XX:HeapDumpPath=" + dir));
            args.addAll(Arrays.asList(c).subList(1, c.length - 1));
            String last = c[c.length - 1];
            if (last.equals("native4096")) args.addAll(List.of("OomDiag", "native", "4096")); else args.addAll(List.of("OomDiag", last));
            List<String> out = c[0].contains("ulimit") ? runLimited(3_000_000, args.toArray(String[]::new)) : run(args.toArray(String[]::new));
            long files;
            long bytes = 0;
            try (var s = Files.list(dir)) { List<Path> ps = s.toList(); files = ps.size(); for (Path p : ps) { bytes += Files.size(p); Files.delete(p); } }
            Files.delete(dir);
            // 같은 OOM에 -XX:+ExitOnOutOfMemoryError가 반응하나
            List<String> ex = new ArrayList<>(List.of("-XX:+ExitOnOutOfMemoryError"));
            ex.addAll(args.subList(2, args.size()));
            List<String> exOut = c[0].contains("ulimit") ? runLimited(3_000_000, ex.toArray(String[]::new)) : run(ex.toArray(String[]::new));
            boolean exited = exOut.stream().anyMatch(l -> l.startsWith("Terminating due to"));
            lines.add(String.format("%-24s 힙 덤프 %-14s · ExitOnOutOfMemoryError %s", c[0], files > 0 ? "남음 (" + (bytes >> 20) + " MiB)" : "없음",
                    exited ? "종료함 " + exOut.get(exOut.size() - 1) : "반응 안 함(catch로 잡힘) " + exOut.get(exOut.size() - 1)));
        }
        List<String> on = run("-Xmx64m", "-XX:OnOutOfMemoryError=echo [OnOutOfMemoryError] ran for pid=%p", "OomDiag", "leak");
        lines.add("OnOutOfMemoryError        " + on.stream().filter(l -> l.contains("[OnOutOfMemoryError]") && !l.startsWith("#")).findFirst().orElse("(출력 없음)").replaceAll("pid=\\d+", "pid=…"));
        show("⑧ -XX:+HeapDumpOnOutOfMemoryError·ExitOnOutOfMemoryError는 어떤 OOM에 반응하나 + OnOutOfMemoryError", lines);
    }
}
