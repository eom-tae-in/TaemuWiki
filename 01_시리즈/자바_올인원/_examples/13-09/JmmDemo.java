import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 13-09 자바 메모리 모델 실험.
 *   java JmmDemo        → ①~④ 전부
 *   java JmmDemo 1      → ① 저장 버퍼 리트머스(SB)와 메시지 전달(MP)만
 *   java JmmDemo 2      → ② 멈추지 않는 루프: JIT 탓인가 캐시 탓인가
 *   java JmmDemo 3      → ③ long 쪼개짐
 *   java JmmDemo 4      → ④ 접근 모드별 비용
 */
public class JmmDemo {
    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("child")) { childMain(a[1]); return; }
        Set<String> only = new HashSet<>(Arrays.asList(a));
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개, " + System.getProperty("os.arch"));
        if (only.isEmpty() || only.contains("1")) litmus();
        if (only.isEmpty() || only.contains("2")) hoisting();
        if (only.isEmpty() || only.contains("3")) tearing();
        if (only.isEmpty() || only.contains("4")) cost();
    }

    // ───────────────────────── ① 리트머스 테스트 ─────────────────────────
    static final class S { int x, y; }
    static final VarHandle X, Y;
    static {
        try {
            X = MethodHandles.lookup().findVarHandle(S.class, "x", int.class);
            Y = MethodHandles.lookup().findVarHandle(S.class, "y", int.class);
        } catch (ReflectiveOperationException e) { throw new Error(e); }
    }
    static final int BATCH = 50_000, BATCHES = 100;
    static volatile CountDownLatch latch;

    /** 두 행위자가 같은 배열을 동시에 훑으며 i번째 객체에서 각자 할 일을 함. jcstress와 같은 방식. */
    interface Actor { void run(S s, int[] r, int i); }

    static long[] harness(Actor a1, Actor a2) throws Exception {
        S[] st = new S[BATCH];
        int[] r1 = new int[BATCH], r2 = new int[BATCH];
        long[] cnt = new long[4];                       // 00 01 10 11
        AtomicInteger epoch = new AtomicInteger();
        Thread[] ts = new Thread[2];
        Actor[] as = { a1, a2 };
        int[][] rs = { r1, r2 };
        for (int k = 0; k < 2; k++) {
            final int me = k;
            ts[k] = new Thread(() -> {
                for (int b = 1; b <= BATCHES; b++) {
                    while (epoch.get() < b) Thread.onSpinWait();
                    Actor act = as[me]; int[] r = rs[me];
                    for (int i = 0; i < BATCH; i++) act.run(st[i], r, i);
                    latch.countDown();
                }
            });
            ts[k].setDaemon(true);
            ts[k].start();
        }
        for (int b = 1; b <= BATCHES; b++) {
            for (int i = 0; i < BATCH; i++) st[i] = new S();
            latch = new CountDownLatch(2);
            epoch.set(b);
            latch.await();                               // 메인은 잠들어 코어를 두 행위자에게 양보
            for (int i = 0; i < BATCH; i++) cnt[r1[i] * 2 + r2[i]]++;
        }
        for (Thread t : ts) t.join();
        return cnt;
    }

    static void report(String name, long[] c, String bad) {
        long total = Arrays.stream(c).sum();
        System.out.printf("   %-34s (0,0) %,10d  (0,1) %,10d  (1,0) %,10d  (1,1) %,10d   ← %s %,d번%n",
                name, c[0], c[1], c[2], c[3], bad, bad.equals("(0,0)") ? c[0] : c[2]);
    }

    static void litmus() throws Exception {
        System.out.println("① 리트머스 테스트 — 각 " + String.format("%,d", BATCH * BATCHES) + "번, 결과 (r1, r2)의 분포");
        System.out.println("   SB(저장 버퍼): 스레드1 { x = 1; r1 = y; }  스레드2 { y = 1; r2 = x; }   — (0,0)이면 '둘 다 상대의 쓰기를 못 봄'");
        for (int round = 0; round < 2; round++) {
            report("SB 평범한 필드", harness(
                    (s, r, i) -> { s.x = 1; r[i] = s.y; },
                    (s, r, i) -> { s.y = 1; r[i] = s.x; }), "(0,0)");
            report("SB release 쓰기 / acquire 읽기", harness(
                    (s, r, i) -> { X.setRelease(s, 1); r[i] = (int) Y.getAcquire(s); },
                    (s, r, i) -> { Y.setRelease(s, 1); r[i] = (int) X.getAcquire(s); }), "(0,0)");
            report("SB volatile 쓰기 / volatile 읽기", harness(
                    (s, r, i) -> { X.setVolatile(s, 1); r[i] = (int) Y.getVolatile(s); },
                    (s, r, i) -> { Y.setVolatile(s, 1); r[i] = (int) X.getVolatile(s); }), "(0,0)");
            report("SB 평범한 필드 + fullFence()", harness(
                    (s, r, i) -> { s.x = 1; VarHandle.fullFence(); r[i] = s.y; },
                    (s, r, i) -> { s.y = 1; VarHandle.fullFence(); r[i] = s.x; }), "(0,0)");
        }
        System.out.println("   MP(메시지 전달): 스레드1 { x = 1; y = 1; }  스레드2 { r1 = y; r2 = x; }   — (1,0)이면 '깃발은 봤는데 데이터는 못 봄'");
        for (int round = 0; round < 2; round++) {
            report("MP 평범한 필드", harness(
                    (s, r, i) -> { s.x = 1; s.y = 1; r[i] = 0; },
                    (s, r, i) -> { int f = s.y; int d = s.x; r[i] = f; dataOut[i] = d; }, true), "(1,0)");
            report("MP 깃발만 volatile", harness(
                    (s, r, i) -> { s.x = 1; Y.setVolatile(s, 1); r[i] = 0; },
                    (s, r, i) -> { int f = (int) Y.getVolatile(s); int d = s.x; r[i] = f; dataOut[i] = d; }, true), "(1,0)");
        }
    }

    // MP는 스레드2만 결과 두 개를 내므로 따로 모음
    static final int[] dataOut = new int[BATCH];
    static long[] harness(Actor a1, Actor a2, boolean mp) throws Exception {
        S[] st = new S[BATCH];
        int[] r1 = new int[BATCH], r2 = new int[BATCH];
        long[] cnt = new long[4];
        AtomicInteger epoch = new AtomicInteger();
        Actor[] as = { a1, a2 };
        int[][] rs = { r1, r2 };
        Thread[] ts = new Thread[2];
        for (int k = 0; k < 2; k++) {
            final int me = k;
            ts[k] = new Thread(() -> {
                for (int b = 1; b <= BATCHES; b++) {
                    while (epoch.get() < b) Thread.onSpinWait();
                    Actor act = as[me]; int[] r = rs[me];
                    for (int i = 0; i < BATCH; i++) act.run(st[i], r, i);
                    latch.countDown();
                }
            });
            ts[k].setDaemon(true);
            ts[k].start();
        }
        for (int b = 1; b <= BATCHES; b++) {
            for (int i = 0; i < BATCH; i++) st[i] = new S();
            latch = new CountDownLatch(2);
            epoch.set(b);
            latch.await();                               // 메인은 잠들어 코어를 두 행위자에게 양보
            for (int i = 0; i < BATCH; i++) cnt[r2[i] * 2 + dataOut[i]]++;   // (깃발, 데이터)
        }
        for (Thread t : ts) t.join();
        return cnt;
    }

    // ───────────────────────── ② 멈추지 않는 루프 ─────────────────────────
    static void hoisting() throws Exception {
        System.out.println("② while (!stop) 루프 — 0.3초 뒤 다른 스레드가 stop = true, 최대 3초 기다림 (각각 새 JVM)");
        String[][] cases = {
                {"평범한 boolean, 기본(JIT)", "plain"},
                {"평범한 boolean, -Xint(인터프리터만)", "plain", "-Xint"},
                {"평범한 boolean, C1만(-XX:TieredStopAtLevel=1)", "plain", "-XX:TieredStopAtLevel=1"},
                {"평범한 boolean + Thread.onSpinWait()", "spinwait"},
                {"평범한 boolean + 빈 synchronized 블록", "sync"},
                {"VarHandle getOpaque로 읽기", "opaque"},
                {"volatile boolean", "volatile"},
        };
        for (String[] c : cases) {
            List<String> cmd = new ArrayList<>(List.of("java", "-Dstdout.encoding=UTF-8"));
            cmd.addAll(Arrays.asList(c).subList(2, c.length));
            cmd.addAll(List.of("-cp", System.getProperty("java.class.path"), "JmmDemo", "child", c[1]));
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked")).reduce("", String::concat).strip();
            p.waitFor();
            System.out.printf("   %-42s → %s%n", c[0], out);
        }
    }

    static boolean stop;
    static volatile boolean vstop;
    static final Object LOCK = new Object();
    static final VarHandle STOP;
    static {
        try { STOP = MethodHandles.lookup().findStaticVarHandle(JmmDemo.class, "stop", boolean.class); }
        catch (ReflectiveOperationException e) { throw new Error(e); }
    }
    static volatile long seenAt;

    static void childMain(String mode) throws Exception {
        long[] spins = new long[1];
        Runnable body = switch (mode) {
            case "plain" -> () -> { long n = 0; while (!stop) n++; spins[0] = n; seenAt = System.nanoTime(); };
            case "spinwait" -> () -> { long n = 0; while (!stop) { n++; Thread.onSpinWait(); } spins[0] = n; seenAt = System.nanoTime(); };
            case "sync" -> () -> { long n = 0; while (!stop) { n++; synchronized (LOCK) { } } spins[0] = n; seenAt = System.nanoTime(); };
            case "opaque" -> () -> { long n = 0; while (!(boolean) STOP.getOpaque()) n++; spins[0] = n; seenAt = System.nanoTime(); };
            case "volatile" -> () -> { long n = 0; while (!vstop) n++; spins[0] = n; seenAt = System.nanoTime(); };
            default -> throw new IllegalArgumentException(mode);
        };
        Thread t = new Thread(body);
        t.setDaemon(true);
        t.start();
        Thread.sleep(300);
        long set = System.nanoTime();
        stop = true; vstop = true;
        t.join(3000);
        if (t.isAlive()) System.out.println("3초 뒤에도 돌고 있음 ✗");
        else System.out.printf("%.3f ms 만에 멈춤 (반복 %,d번)%n", (seenAt - set) / 1e6, spins[0]);
        System.exit(0);
    }

    // ───────────────────────── ③ long 쪼개짐 ─────────────────────────
    static long shared;
    static void tearing() throws Exception {
        System.out.println("③ long 쪼개짐 — 한 스레드는 0과 -1(모든 비트 1)을 번갈아 쓰고, 다른 스레드는 다른 값이 보이는지 확인 (2초)");
        long[] torn = new long[1], reads = new long[1];
        boolean[] end = new boolean[1];
        Thread w = new Thread(() -> { long v = 0; long until = System.nanoTime() + 2_000_000_000L; while (System.nanoTime() < until) { for (int k = 0; k < 1000; k++) { shared = v; v = ~v; } } end[0] = true; });
        Thread r = new Thread(() -> { long until = System.nanoTime() + 2_000_000_000L; while (System.nanoTime() < until) { for (int k = 0; k < 1000; k++) { long s = shared; if (s != 0 && s != -1) torn[0]++; reads[0]++; } } });
        w.start(); r.start(); w.join(); r.join();
        System.out.printf("   읽기 %,d번 중 쪼개진 값 %d번 (64비트 JVM)%n", reads[0], torn[0]);
    }

    // ───────────────────────── ④ 비용 ─────────────────────────
    static final class F { int f; }
    static final VarHandle FF;
    static {
        try { FF = MethodHandles.lookup().findVarHandle(F.class, "f", int.class); }
        catch (ReflectiveOperationException e) { throw new Error(e); }
    }
    static int sink;

    static void cost() {
        System.out.println("④ 한 스레드에서 같은 필드에 1억 번 쓰기 / 읽기 (각 5번 중 가장 빠른 값)");
        F o = new F();
        final int N = 100_000_000;
        String[] names = { "평범한 쓰기 o.f = i", "setOpaque", "setRelease", "setVolatile(= volatile 쓰기)",
                           "평범한 읽기 합계", "getAcquire 읽기 합계", "getVolatile 읽기 합계" };
        for (int m = 0; m < names.length; m++) {
            long best = Long.MAX_VALUE;
            for (int rep = 0; rep < 5; rep++) {
                long t0 = System.nanoTime();
                int s = 0;
                switch (m) {
                    case 0 -> { for (int i = 0; i < N; i++) o.f = i; }
                    case 1 -> { for (int i = 0; i < N; i++) FF.setOpaque(o, i); }
                    case 2 -> { for (int i = 0; i < N; i++) FF.setRelease(o, i); }
                    case 3 -> { for (int i = 0; i < N; i++) FF.setVolatile(o, i); }
                    case 4 -> { for (int i = 0; i < N; i++) s += o.f; }
                    case 5 -> { for (int i = 0; i < N; i++) s += (int) FF.getAcquire(o); }
                    case 6 -> { for (int i = 0; i < N; i++) s += (int) FF.getVolatile(o); }
                }
                sink += s;
                best = Math.min(best, System.nanoTime() - t0);
            }
            System.out.printf("   %-30s %7.1f ms  (%.2f ns/번)%n", names[m], best / 1e6, (double) best / N);
        }
    }
}
