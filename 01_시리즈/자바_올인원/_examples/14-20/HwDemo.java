import java.lang.invoke.*;
import java.nio.file.*;
import java.util.*;

/**
 * 14-20 하드웨어와 동시성 — 캐시 줄, 거짓 공유, @Contended.
 *   javac --add-exports java.base/jdk.internal.vm.annotation=ALL-UNNAMED --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -d out HwDemo.java
 *   java -cp out HwDemo     (⑤는 -XX:-RestrictContended를 준 새 JVM에서)
 */
public class HwDemo {
    static long sink;

    public static void main(String[] a) throws Exception {
        if (a.length == 1 && a[0].equals("contended")) { contendedChild(); return; }
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        cacheInfo();
        stride();
        workingSet();
        falseSharing();
        contended();
    }

    // ───────────── ① 캐시 정보 ─────────────
    static void cacheInfo() throws Exception {
        System.out.println("① 이 CPU의 캐시 (/sys/devices/system/cpu/cpu0/cache)");
        for (int i = 0; i < 4; i++) {
            Path d = Path.of("/sys/devices/system/cpu/cpu0/cache/index" + i);
            if (!Files.exists(d)) continue;
            String r = String.format("   L%s %-11s %8s · 캐시 줄 %s바이트 · %s-way · 공유 CPU %s", rd(d, "level"), rd(d, "type"), rd(d, "size"),
                    rd(d, "coherency_line_size"), rd(d, "ways_of_associativity"), rd(d, "shared_cpu_list"));
            System.out.println(r);
        }
    }
    static String rd(Path d, String f) { try { return Files.readString(d.resolve(f)).trim(); } catch (Exception e) { return "?"; } }

    // ───────────── ② 간격(stride)을 두고 읽기 ─────────────
    static void stride() {
        System.out.println("② int 6,400만 개(256 MiB) 배열을 간격 k로 건너뛰며 읽기 — 읽은 칸 수가 1/k로 줄어도 시간은?");
        int[] arr = new int[64 * 1024 * 1024];
        for (int i = 0; i < arr.length; i += 1024) arr[i] = i;
        for (int warm = 0; warm < 2; warm++) for (int k : new int[] { 1, 2, 4, 8, 16, 32, 64, 128 }) {
            long best = Long.MAX_VALUE;
            for (int rep = 0; rep < 3; rep++) {
                long t0 = System.nanoTime(); long s = 0;
                for (int i = 0; i < arr.length; i += k) s += arr[i];
                best = Math.min(best, System.nanoTime() - t0); sink += s;
            }
            if (warm == 1) System.out.printf("   간격 %3d (%4d바이트): 읽은 칸 %,11d · 전체 %6.1f ms · 한 칸당 %6.2f ns%n", k, k * 4, arr.length / k, best / 1e6, best / (double) (arr.length / k));
        }
    }

    // ───────────── ③ 작업 집합 크기와 지연 ─────────────
    static void workingSet() {
        System.out.println("③ 무작위 포인터 따라가기 — 배열 크기별 한 번 읽기 지연(앞 칸 값이 다음 칸 위치)");
        for (int kib : new int[] { 16, 32, 256, 1024, 2048, 8192, 65536, 262144 }) {
            int n = kib * 1024 / 4;
            int[] next = new int[n];
            // 하나의 큰 원(사이클)이 되도록 섞기 — xorshift로 결정적
            int[] order = new int[n];
            for (int i = 0; i < n; i++) order[i] = i;
            int x = 0x2545F491;
            for (int i = n - 1; i > 0; i--) { x ^= x << 13; x ^= x >>> 17; x ^= x << 5; int j = (x >>> 1) % (i + 1); int t = order[i]; order[i] = order[j]; order[j] = t; }
            for (int i = 0; i < n; i++) next[order[i]] = order[(i + 1) % n];
            int steps = 20_000_000;
            long best = Long.MAX_VALUE;
            for (int rep = 0; rep < 3; rep++) {
                int p = 0; long t0 = System.nanoTime();
                for (int i = 0; i < steps; i++) p = next[p];
                best = Math.min(best, System.nanoTime() - t0); sink += p;
            }
            String where = kib <= 48 ? "L1 안" : kib <= 2048 ? "L2 안" : kib <= 65536 ? "L3 안(이 VM 기준)" : "L3 밖/메모리";
            System.out.printf("   %,9d KiB: %6.2f ns  (%s)%n", kib, best / (double) steps, where);
        }
    }

    // ───────────── ④ 거짓 공유 ─────────────
    static final VarHandle LONGS = MethodHandles.arrayElementVarHandle(long[].class);
    static long run2(long[] arr, int i, int j, long iters, boolean atomic) throws InterruptedException {
        Runnable ra = atomic ? () -> { for (long k = 0; k < iters; k++) LONGS.getAndAdd(arr, i, 1L); }
                             : () -> { for (long k = 0; k < iters; k++) LONGS.setOpaque(arr, i, (long) LONGS.getOpaque(arr, i) + 1); };
        Runnable rb = atomic ? () -> { for (long k = 0; k < iters; k++) LONGS.getAndAdd(arr, j, 1L); }
                             : () -> { for (long k = 0; k < iters; k++) LONGS.setOpaque(arr, j, (long) LONGS.getOpaque(arr, j) + 1); };
        Thread a = new Thread(ra), b = new Thread(rb);
        long t0 = System.nanoTime(); a.start(); b.start(); a.join(); b.join();
        if (arr[i] != iters || arr[j] != iters) throw new AssertionError();
        return System.nanoTime() - t0;
    }
    static void falseSharing() throws Exception {
        System.out.println("④ 두 스레드가 각자 자기 칸만 5천만 번 증가 — 칸 사이 거리에 따라 (3번 중 가장 빠른 값)");
        long iters = 50_000_000L;
        run2(new long[64], 0, 32, 5_000_000, true); run2(new long[64], 0, 32, 5_000_000, false);
        for (boolean atomic : new boolean[] { true, false }) {
            System.out.println("   " + (atomic ? "getAndAdd (lock xadd — 원자적 쓰기)" : "getOpaque + setOpaque (울타리 없는 평범한 쓰기)"));
            long[] single = new long[64];
            long t0 = System.nanoTime();
            for (long k = 0; k < iters; k++) { if (atomic) LONGS.getAndAdd(single, 0, 1L); else LONGS.setOpaque(single, 0, (long) LONGS.getOpaque(single, 0) + 1); }
            System.out.printf("     %-36s %,6d ms%n", "스레드 하나 (기준)", (System.nanoTime() - t0) / 1_000_000);
            for (int[] p : new int[][] { { 0, 1 }, { 0, 5 }, { 0, 8 }, { 0, 16 } }) {
                long best = Long.MAX_VALUE;
                for (int rep = 0; rep < 3; rep++) best = Math.min(best, run2(new long[64], p[0], p[1], iters, atomic));
                System.out.printf("     %-36s %,6d ms%n", String.format("arr[%d]와 arr[%d] (%d바이트 떨어짐)", p[0], p[1], (p[1] - p[0]) * 8), best / 1_000_000);
            }
        }
        System.out.println("   (배열의 시작 주소는 8바이트 단위로만 맞춰져서, 몇 번째 칸에서 64바이트 줄이 바뀌는지는 실행마다 달라요 — 8칸 이상 떨어져야 확실히 다른 줄)");
    }

    // ───────────── ⑤ @Contended ─────────────
    static void contended() throws Exception {
        System.out.println("⑤ 필드 둘이 붙어 있는 객체 vs @Contended로 띄운 객체 (새 JVM: -XX:-RestrictContended)");
        String jbin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Process p = new ProcessBuilder(jbin, "-XX:-RestrictContended", "-Dstdout.encoding=UTF-8",
                "--add-exports", "java.base/jdk.internal.misc=ALL-UNNAMED", "--add-exports", "java.base/jdk.internal.vm.annotation=ALL-UNNAMED",
                "-cp", System.getProperty("java.class.path"), "HwDemo", "contended").redirectErrorStream(true).start();
        new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).forEach(l -> System.out.println("   " + l));
        p.waitFor();
    }
    static final class Plain { volatile long a; volatile long b; }
    static final class Padded { @jdk.internal.vm.annotation.Contended volatile long a; @jdk.internal.vm.annotation.Contended volatile long b; }
    static void contendedChild() throws Exception {
        var U = jdk.internal.misc.Unsafe.getUnsafe();
        System.out.printf("Plain:  a 오프셋 %d, b 오프셋 %d (%d바이트 차이)%n", U.objectFieldOffset(Plain.class, "a"), U.objectFieldOffset(Plain.class, "b"),
                U.objectFieldOffset(Plain.class, "b") - U.objectFieldOffset(Plain.class, "a"));
        System.out.printf("Padded: a 오프셋 %d, b 오프셋 %d (%d바이트 차이)%n", U.objectFieldOffset(Padded.class, "a"), U.objectFieldOffset(Padded.class, "b"),
                U.objectFieldOffset(Padded.class, "b") - U.objectFieldOffset(Padded.class, "a"));
        long iters = 50_000_000L;
        for (int kind = 0; kind < 2; kind++) {
            long best = Long.MAX_VALUE;
            for (int rep = 0; rep < 3; rep++) {
                Object o = kind == 0 ? new Plain() : new Padded();
                Thread x = new Thread(() -> { if (o instanceof Plain pl) for (long k = 0; k < iters; k++) pl.a++; else { Padded pd = (Padded) o; for (long k = 0; k < iters; k++) pd.a++; } });
                Thread y = new Thread(() -> { if (o instanceof Plain pl) for (long k = 0; k < iters; k++) pl.b++; else { Padded pd = (Padded) o; for (long k = 0; k < iters; k++) pd.b++; } });
                long t0 = System.nanoTime(); x.start(); y.start(); x.join(); y.join();
                best = Math.min(best, System.nanoTime() - t0);
            }
            System.out.printf("%-34s 두 스레드가 자기 volatile 필드를 5천만 번씩 ++ %,6d ms%n", kind == 0 ? "Plain(붙어 있음)" : "Padded(@Contended)", best / 1_000_000);
        }
        System.out.println("객체 크기: Plain " + sizeOf(U, Plain.class) + "바이트 · Padded " + sizeOf(U, Padded.class) + "바이트 이상");
    }
    static long sizeOf(jdk.internal.misc.Unsafe U, Class<?> c) {
        long max = 0;
        for (var f : c.getDeclaredFields()) if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) max = Math.max(max, U.objectFieldOffset(f) + 8);
        return max;
    }
}
