import java.lang.management.*;
import java.nio.file.*;
import java.util.*;

/**
 * 16-01 메모리 관리의 기초 — C의 수동 해제(누수·해제 후 사용·이중 해제)와 자바의 GC 비교,
 * 쓰레기 4 GiB를 64 MiB 힙에서, 참조를 쥐면 OOM, System.gc()는 요청일 뿐.
 *   javac -d out MemBasics.java && java -Dstdout.encoding=UTF-8 -cp out MemBasics      (C 부분은 gcc 필요)
 */
public class MemBasics {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a[0]); return; }
        Path bin = Files.createTempDirectory("mem").resolve("manual");
        if (sh(List.of("gcc", "-O0", "-w", "-o", bin.toString(), Path.of("native/manual.c").toAbsolutePath().toString())).isEmpty()) {
            System.out.println("① C — 해제를 사람이 할 때");
            for (String m : new String[] { "leak", "dangling", "double", "speed" })
                for (String l : sh(List.of(bin.toString(), m))) System.out.println("   [" + m + "] " + l);
        }
        System.out.println("② 자바 — 64 MiB 힙에서 쓰레기 4 GiB 만들기 (새 JVM, -Xmx64m)");
        for (String l : run("-Xmx64m", "churn")) System.out.println("   " + l);
        System.out.println("③ 같은 힙에서 참조를 계속 쥐고 있으면");
        for (String l : run("-Xmx64m", "hold")) System.out.println("   " + l);
        System.out.println("④ 자바의 new 1,000만 번 (32 B 객체, 바로 버림)");
        for (String l : run("-Xmx64m", "speed")) System.out.println("   " + l);
        System.out.println("⑤ System.gc()는 요청일 뿐");
        for (String l : run("-Xmx64m", "explicit")) System.out.println("   기본                    " + l);
        for (String l : run("-XX:+DisableExplicitGC", "explicit")) System.out.println("   -XX:+DisableExplicitGC  " + l);
    }

    static long gcCount() { return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionCount).sum(); }
    static long gcTime() { return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionTime).sum(); }

    static void child(String mode) {
        switch (mode) {
            case "churn" -> {
                long t0 = System.nanoTime(), g0 = gcCount(), gt0 = gcTime(); long sum = 0;
                for (int i = 0; i < 4096; i++) { byte[] b = new byte[1 << 20]; b[i & 1023] = 1; sum += b[i & 1023]; }   // 1 MiB씩 4,096번, 바로 버림
                long ms = (System.nanoTime() - t0) / 1_000_000;
                System.out.printf("4 GiB 할당 완료 · %d ms · GC %d번 · GC 시간 합 %d ms · 지금 힙 사용 %.1f MiB (%d)%n", ms, gcCount() - g0, gcTime() - gt0,
                        ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() / 1048576.0, sum);
            }
            case "hold" -> {
                List<byte[]> keep = new ArrayList<>();
                try { while (true) keep.add(new byte[1 << 20]); }
                catch (OutOfMemoryError e) { int n = keep.size(); keep = null; System.out.println("1 MiB를 " + n + "개 쥐었을 때 → " + e); }
            }
            case "speed" -> {
                long n = 10_000_000; long s = 0; Object[] last = new Object[1];
                for (int r = 0; r < 3; r++) for (long i = 0; i < n; i++) { long[] p = new long[2]; p[0] = i; s += p[0]; last[0] = p; }   // 준비
                long g0 = gcCount(), t0 = System.nanoTime();
                for (long i = 0; i < n; i++) { long[] p = new long[2]; p[0] = i; s += p[0]; last[0] = p; }      // long[2] = 16 + 16 = 32 B
                long t1 = System.nanoTime();
                System.out.printf("new long[2] × 1,000만: %.1f ns/개 · 그동안 GC %d번 (%d)%n", (t1 - t0) / (double) n, gcCount() - g0, s & 1);
            }
            case "explicit" -> {
                long g0 = gcCount(), t0 = System.nanoTime();
                for (int i = 0; i < 20; i++) System.gc();
                System.out.printf("System.gc() 20번 → 실제 GC %d번 · %d ms%n", gcCount() - g0, (System.nanoTime() - t0) / 1_000_000);
            }
        }
    }

    static List<String> run(String flag, String mode) throws Exception {
        return sh(List.of(JAVA, "-Dstdout.encoding=UTF-8", flag, "-cp", System.getProperty("java.class.path"), "MemBasics", mode));
    }
    static List<String> sh(List<String> cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        int rc = p.waitFor();
        if (rc != 0) { List<String> o = new ArrayList<>(out); o.add("(종료 코드 " + rc + (rc == 134 ? " = SIGABRT로 강제 종료" : "") + ")"); return o; }
        return out;
    }
}
