import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 13-10 volatile 실험.
 *   java VolatileDemo      → ①~⑤ 전부
 *   java VolatileDemo 2    → ② 덜 만들어진 객체 보기만
 */
public class VolatileDemo {
    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("child")) { child(a[1]); return; }
        Set<String> only = new HashSet<>(Arrays.asList(a));
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        if (only.isEmpty() || only.contains("1")) lazyRace();
        if (only.isEmpty() || only.contains("2")) partial();
        if (only.isEmpty() || only.contains("3")) singletonCost();
        if (only.isEmpty() || only.contains("4")) cheapReadLock();
        if (only.isEmpty() || only.contains("5")) arrays();
    }

    // ───────────── ① 지연 초기화 경쟁: 몇 개가 만들어지나 ─────────────
    static final AtomicInteger created = new AtomicInteger();
    static final class Single {
        final long born = System.nanoTime();
        int value = 7;
        Single() {
            created.incrementAndGet();
            long until = System.nanoTime() + 20_000;           // 생성에 20 μs 걸린다고 치자
            while (System.nanoTime() < until) Thread.onSpinWait();
        }
    }
    interface Lazy { Single get(); }
    static final class Racy implements Lazy {
        Single inst;
        public Single get() { if (inst == null) inst = new Single(); return inst; }
    }
    static final class Dcl implements Lazy {
        volatile Single inst;
        public Single get() {
            Single s = inst;                                    // volatile 읽기 한 번
            if (s == null) {
                synchronized (this) {
                    s = inst;
                    if (s == null) inst = s = new Single();
                }
            }
            return s;
        }
    }
    static final class SyncMethod implements Lazy {
        Single inst;
        public synchronized Single get() { if (inst == null) inst = new Single(); return inst; }
    }

    static void lazyRace() throws Exception {
        System.out.println("① 두 스레드가 동시에 get() — 1,000번 시도, 객체가 2개 이상 만들어진 횟수");
        for (String name : List.of("검사 없이 지연 초기화", "synchronized 메서드", "DCL + volatile")) {
            int multi = 0, distinct = 0;
            for (int trial = 0; trial < 1000; trial++) {
                Lazy l = switch (name) { case "검사 없이 지연 초기화" -> new Racy(); case "synchronized 메서드" -> new SyncMethod(); default -> new Dcl(); };
                created.set(0);
                CountDownLatch go = new CountDownLatch(1);
                Single[] got = new Single[2];
                Thread[] ts = new Thread[2];
                for (int k = 0; k < 2; k++) {
                    final int me = k;
                    ts[k] = new Thread(() -> { try { go.await(); } catch (InterruptedException e) { } got[me] = l.get(); });
                    ts[k].start();
                }
                go.countDown();
                for (Thread t : ts) t.join();
                if (created.get() > 1) multi++;
                if (got[0] != got[1]) distinct++;
            }
            System.out.printf("   %-24s 2개 이상 생성 %4d번 · 두 스레드가 서로 다른 객체를 받음 %4d번%n", name, multi, distinct);
        }
    }

    // ───────────── ② 덜 만들어진 객체 보기 ─────────────
    static final class Box { int a, b, c, d; Box() { a = 1; b = 2; c = 3; d = 4; } }
    static final class FBox { final int a, b, c, d; FBox() { a = 1; b = 2; c = 3; d = 4; } }
    static final class Slot { Box plain; volatile Box vol; FBox fin; }
    static final int BATCH = 50_000, BATCHES = 100;
    static volatile CountDownLatch latch;

    interface Actor { int run(Slot s); }

    static long[] harness(Actor writer, Actor reader) throws Exception {
        Slot[] st = new Slot[BATCH];
        int[] res = new int[BATCH];
        long[] cnt = new long[3];   // 0: 아직 null, 1: 다 만들어진 객체, 2: 덜 만들어진 객체
        AtomicInteger epoch = new AtomicInteger();
        Thread w = new Thread(() -> {
            for (int b = 1; b <= BATCHES; b++) {
                while (epoch.get() < b) Thread.onSpinWait();
                for (int i = 0; i < BATCH; i++) writer.run(st[i]);
                latch.countDown();
            }
        });
        Thread r = new Thread(() -> {
            for (int b = 1; b <= BATCHES; b++) {
                while (epoch.get() < b) Thread.onSpinWait();
                for (int i = 0; i < BATCH; i++) res[i] = reader.run(st[i]);
                latch.countDown();
            }
        });
        w.setDaemon(true); r.setDaemon(true); w.start(); r.start();
        for (int b = 1; b <= BATCHES; b++) {
            for (int i = 0; i < BATCH; i++) st[i] = new Slot();
            latch = new CountDownLatch(2);
            epoch.set(b);
            latch.await();
            for (int i = 0; i < BATCH; i++) cnt[res[i]]++;
        }
        return cnt;
    }

    static void partial() throws Exception {
        System.out.println("② 한 스레드는 new Box()를 필드에 대입, 다른 스레드는 그 필드를 읽어 a+b+c+d를 확인 (500만 번씩)");
        for (int round = 0; round < 2; round++) {
            long[] p = harness(s -> { s.plain = new Box(); return 0; },
                    s -> { Box x = s.plain; if (x == null) return 0; return x.a + x.b + x.c + x.d == 10 ? 1 : 2; });
            long[] v = harness(s -> { s.vol = new Box(); return 0; },
                    s -> { Box x = s.vol; if (x == null) return 0; return x.a + x.b + x.c + x.d == 10 ? 1 : 2; });
            long[] f = harness(s -> { s.fin = new FBox(); return 0; },
                    s -> { FBox x = s.fin; if (x == null) return 0; return x.a + x.b + x.c + x.d == 10 ? 1 : 2; });
            System.out.printf("   평범한 필드로 공개     null %,9d · 완성 %,9d · 덜 만들어짐 %d%n", p[0], p[1], p[2]);
            System.out.printf("   volatile 필드로 공개   null %,9d · 완성 %,9d · 덜 만들어짐 %d%n", v[0], v[1], v[2]);
            System.out.printf("   final 필드 객체를 평범하게 공개  null %,9d · 완성 %,9d · 덜 만들어짐 %d%n", f[0], f[1], f[2]);
        }
    }

    // ───────────── ③ 싱글톤 얻기 비용 ─────────────
    static final class Holder { static final Single I = new Single(); }
    enum E { INSTANCE; int value = 7; }
    static final SyncMethod SM = new SyncMethod();
    static final Dcl DCL = new Dcl();
    static int sink;

    static long loop(int mode, int n) {
        long t0 = System.nanoTime();
        int s = 0;
        switch (mode) {
            case 0 -> { for (int i = 0; i < n; i++) s += SM.get().value; }
            case 1 -> { for (int i = 0; i < n; i++) s += DCL.get().value; }
            case 2 -> { for (int i = 0; i < n; i++) s += Holder.I.value; }
            case 3 -> { for (int i = 0; i < n; i++) s += E.INSTANCE.value; }
        }
        sink += s;
        return System.nanoTime() - t0;
    }

    static void singletonCost() throws Exception {
        System.out.println("③ 싱글톤 얻기 1억 번 (5번 중 가장 빠른 값) — 스레드 1개 / 스레드 2개가 동시에");
        String[] names = { "synchronized 메서드", "DCL + volatile", "홀더 클래스", "enum" };
        final int N = 100_000_000;
        for (int m = 0; m < 4; m++) {
            long one = Long.MAX_VALUE, two = Long.MAX_VALUE;
            for (int rep = 0; rep < 5; rep++) {
                one = Math.min(one, loop(m, N));
                final int mode = m;
                long[] t = new long[2];
                Thread x = new Thread(() -> t[0] = loop(mode, N)), y = new Thread(() -> t[1] = loop(mode, N));
                x.start(); y.start(); x.join(); y.join();
                two = Math.min(two, Math.max(t[0], t[1]));
            }
            System.out.printf("   %-18s 1스레드 %7.1f ms (%.2f ns/번) · 2스레드 %7.1f ms (%.2f ns/번)%n",
                    names[m], one / 1e6, (double) one / N, two / 1e6, (double) two / N);
        }
    }

    // ───────────── ④ 읽기는 volatile, 쓰기는 synchronized ─────────────
    static final class SyncCounter { private int v; synchronized void inc() { v++; } synchronized int get() { return v; } }
    static final class CheapCounter { private volatile int v; synchronized void inc() { v++; } int get() { return v; } }

    static void cheapReadLock() throws Exception {
        System.out.println("④ 읽는 스레드 2개가 각 5천만 번 get(), 쓰는 스레드 1개가 1 ms마다 1,000번 inc() (3번 중 가장 빠른 값)");
        for (int kind = 0; kind < 2; kind++) {
            long best = Long.MAX_VALUE; int last = 0;
            for (int rep = 0; rep < 3; rep++) {
                SyncCounter sc = new SyncCounter(); CheapCounter cc = new CheapCounter();
                final int k = kind;
                AtomicBoolean done = new AtomicBoolean();
                Thread writer = new Thread(() -> {
                    while (!done.get()) {
                        for (int i = 0; i < 1000; i++) { if (k == 0) sc.inc(); else cc.inc(); }
                        LockSupport_parkMillis(1);
                    }
                });
                writer.start();
                long[] t = new long[2];
                Thread[] rs = new Thread[2];
                for (int j = 0; j < 2; j++) {
                    final int me = j;
                    rs[j] = new Thread(() -> {
                        long t0 = System.nanoTime(); int s = 0;
                        for (int i = 0; i < 50_000_000; i++) s += (k == 0 ? sc.get() : cc.get()) & 1;
                        sink += s; t[me] = System.nanoTime() - t0;
                    });
                    rs[j].start();
                }
                for (Thread r : rs) r.join();
                done.set(true); writer.join();
                best = Math.min(best, Math.max(t[0], t[1]));
                last = k == 0 ? sc.get() : cc.get();
            }
            System.out.printf("   %-34s 읽기 %7.1f ms (%.2f ns/번), 최종 값 %,d%n",
                    kind == 0 ? "get()도 synchronized" : "get()은 volatile 읽기만", best / 1e6, best / 5e7, last);
        }
    }
    static void LockSupport_parkMillis(long ms) { java.util.concurrent.locks.LockSupport.parkNanos(ms * 1_000_000); }

    // ───────────── ⑤ 배열 원소 ─────────────
    static void arrays() throws Exception {
        System.out.println("⑤ while (arr[0] == 0) 반복 — 0.3초 뒤 다른 스레드가 arr[0] = 1 (각각 새 JVM, 최대 3초)");
        String[][] cases = { {"final int[] arr (참조도 원소도 평범)", "final"}, {"volatile int[] arr (참조만 volatile)", "volref"},
                             {"AtomicIntegerArray.get(0)", "atomic"} };
        for (String[] c : cases) {
            Process p = new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "VolatileDemo", "child", c[1])
                    .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked")).reduce("", String::concat).strip();
            p.waitFor();
            System.out.printf("   %-38s → %s%n", c[0], out);
        }
    }
    static final int[] FARR = new int[1];
    static volatile int[] VARR = new int[1];
    static final AtomicIntegerArray AARR = new AtomicIntegerArray(1);
    static volatile long seen;

    static void child(String mode) throws Exception {
        Runnable body = switch (mode) {
            case "final" -> () -> { long n = 0; while (FARR[0] == 0) n++; seen = System.nanoTime(); };
            case "volref" -> () -> { long n = 0; while (VARR[0] == 0) n++; seen = System.nanoTime(); };
            case "atomic" -> () -> { long n = 0; while (AARR.get(0) == 0) n++; seen = System.nanoTime(); };
            default -> throw new IllegalArgumentException(mode);
        };
        Thread t = new Thread(body);
        t.setDaemon(true); t.start();
        Thread.sleep(300);
        long set = System.nanoTime();
        switch (mode) { case "final" -> FARR[0] = 1; case "volref" -> VARR[0] = 1; default -> AARR.set(0, 1); }
        t.join(3000);
        System.out.println(t.isAlive() ? "3초 뒤에도 돌고 있음 ✗" : String.format("%.3f ms 만에 멈춤", (seen - set) / 1e6));
        System.exit(0);
    }
}
