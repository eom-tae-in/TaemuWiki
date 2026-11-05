import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 13-01 동시성 vs 병렬성 실습 ①~⑥
 * ①② 는 코어 2개와, taskset으로 코어 1개만 준 JVM에서 각각 재요(리눅스).
 */
public class ConcDemo {
    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("child")) { child(args[1]); return; }
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) cores("io");
        if (only.isEmpty() || only.contains("2")) cores("cpu");
        if (only.isEmpty() || only.contains("3")) amdahl();
        if (only.isEmpty() || only.contains("4")) lostUpdates();
        if (only.isEmpty() || only.contains("5")) visibility();
        if (only.isEmpty() || only.contains("6")) interleavings();
    }

    static void cores(String kind) throws Exception {
        String cp = System.getProperty("java.class.path");
        System.out.println(kind.equals("io") ? "① 기다리는 일(sleep 100 ms) 20개" : "② 계산하는 일(같은 계산을 4조각으로)");
        for (String[] cmd : new String[][]{{"java", "-Dstdout.encoding=UTF-8", "-cp", cp, "ConcDemo", "child", kind},
                                           {"taskset", "-c", "0", "java", "-Dstdout.encoding=UTF-8", "-cp", cp, "ConcDemo", "child", kind}}) {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked")).reduce("", (a, b) -> a + b);
            p.waitFor();
            System.out.println("   " + (cmd[0].equals("taskset") ? "코어 1개(taskset)" : "코어 2개        ") + " → " + out);
        }
    }

    static void child(String kind) throws Exception {
        int cores = Runtime.getRuntime().availableProcessors();
        if (kind.equals("io")) {
            Runnable task = () -> { try { Thread.sleep(100); } catch (InterruptedException e) { } };
            long t = System.nanoTime();
            for (int i = 0; i < 20; i++) task.run();
            long seq = (System.nanoTime() - t) / 1_000_000;
            t = System.nanoTime();
            List<Thread> ts = new ArrayList<>();
            for (int i = 0; i < 20; i++) ts.add(Thread.ofPlatform().start(task));
            for (Thread th : ts) th.join();
            long conc = (System.nanoTime() - t) / 1_000_000;
            System.out.printf("availableProcessors=%d · 하나씩 %d ms · 스레드 20개로 %d ms", cores, seq, conc);
        } else {
            long chunk = 150_000_000L;
            work(chunk / 10);                                                  // 데우기
            StringBuilder sb = new StringBuilder("availableProcessors=" + cores);
            long base = 0;
            for (int threads : new int[]{1, 2, 4}) {
                long t = System.nanoTime();
                ExecutorService ex = Executors.newFixedThreadPool(threads);
                List<Future<Long>> fs = new ArrayList<>();
                for (int i = 0; i < 4; i++) fs.add(ex.submit(() -> work(chunk)));
                long sum = 0;
                for (Future<Long> f : fs) sum += f.get();
                ex.shutdown();
                long ms = (System.nanoTime() - t) / 1_000_000;
                if (threads == 1) base = ms;
                sb.append(String.format(" · 스레드 %d개 %d ms(%.2f배)", threads, ms, (double) base / ms));
                if (sum == 42) System.out.print("");                           // 계산을 없애지 못하게
            }
            System.out.print(sb);
        }
    }

    /** 순수 계산: xorshift를 n번 돌려요 */
    static long work(long n) {
        long x = 88172645463325252L, acc = 0;
        for (long i = 0; i < n; i++) { x ^= x << 13; x ^= x >>> 7; x ^= x << 17; acc += x & 1; }
        return acc;
    }

    // ③ 암달의 법칙 — 직렬 구간이 있으면
    static void amdahl() throws Exception {
        long unit = 30_000_000L;
        work(unit);
        System.out.println("③ 일 10조각 중 직렬로만 할 수 있는 조각이 s개일 때 (스레드 2개, 코어 2개)");
        for (int serial : new int[]{0, 2, 5}) {
            long t = System.nanoTime();
            for (int i = 0; i < 10; i++) work(unit);
            long one = System.nanoTime() - t;
            t = System.nanoTime();
            for (int i = 0; i < serial; i++) work(unit);                     // 직렬 구간
            ExecutorService ex = Executors.newFixedThreadPool(2);
            List<Future<Long>> fs = new ArrayList<>();
            for (int i = serial; i < 10; i++) fs.add(ex.submit(() -> work(unit)));
            for (Future<Long> f : fs) f.get();
            ex.shutdown();
            long two = System.nanoTime() - t;
            double p = (10 - serial) / 10.0;
            System.out.printf("   직렬 %d조각(%.0f%%) → 실측 %.2f배 · 암달의 법칙 예측 %.2f배%n", serial, 100 - p * 100, (double) one / two, 1 / ((1 - p) + p / 2));
        }
    }

    // ④ 같은 코드, 다른 결과 — count++ 를 두 스레드가
    static int count;
    static void lostUpdates() throws Exception {
        List<Integer> results = new ArrayList<>();
        for (int run = 0; run < 5; run++) {
            count = 0;
            CountDownLatch go = new CountDownLatch(1);
            Runnable inc = () -> {
                try { go.await(); } catch (InterruptedException e) { }
                for (int i = 0; i < 1_000_000; i++) count++;
            };
            Thread a = new Thread(inc), b = new Thread(inc);
            a.start(); b.start();
            go.countDown();                                                    // 둘을 동시에 출발
            a.join(); b.join();
            results.add(count);
        }
        System.out.println("④ 두 스레드가 동시에 출발해 count++ 를 100만 번씩, 5번 실행 → " + results + " (기대값 2000000)");
    }

    // ⑤ 다른 스레드가 바꾼 값이 안 보일 때
    static boolean stop;
    static volatile boolean vstop;
    static void visibility() throws Exception {
        long[] spins = new long[2];
        Thread plain = new Thread(() -> { long n = 0; while (!stop) n++; spins[0] = n; });
        Thread vol = new Thread(() -> { long n = 0; while (!vstop) n++; spins[1] = n; });
        plain.setDaemon(true); vol.setDaemon(true);
        plain.start(); vol.start();
        Thread.sleep(500);                                                     // JIT이 루프를 컴파일할 시간
        stop = true; vstop = true;
        plain.join(1000); vol.join(1000);
        System.out.println("⑤ 0.5초 뒤 stop = true로 바꾸고 1초 기다림 → 평범한 boolean 루프: " + (plain.isAlive() ? "아직 돌고 있음" : "멈춤")
                + " · volatile boolean 루프: " + (vol.isAlive() ? "아직 돌고 있음" : "멈춤"));
        // 디버깅하려고 루프에 출력을 넣으면? (버리는 스트림이라 화면에는 안 나와요)
        java.io.PrintStream sink = new java.io.PrintStream(java.io.OutputStream.nullOutputStream());
        Thread debug = new Thread(() -> { long n = 0; while (!stop2) { n++; sink.println(n); } });
        debug.setDaemon(true);
        debug.start();
        Thread.sleep(500);
        stop2 = true;
        debug.join(1000);
        System.out.println("   같은 평범한 boolean 루프에 println 한 줄을 넣으면 → " + (debug.isAlive() ? "아직 돌고 있음" : "멈춤") + " (버그가 숨어 버림)");
    }
    static boolean stop2;

    // ⑥ 끼어드는 순서의 수 — 두 스레드가 각각 "읽기 → 1 더해 쓰기"
    static void interleavings() {
        List<String> orders = new ArrayList<>();
        Map<Integer, Integer> finals = new TreeMap<>();
        gen("", 0, 0, orders);
        for (String o : orders) {
            int x = 0, ra = 0, rb = 0, ia = 0, ib = 0;
            for (char c : o.toCharArray()) {
                if (c == 'A') { if (ia++ == 0) ra = x; else x = ra + 1; }
                else { if (ib++ == 0) rb = x; else x = rb + 1; }
            }
            finals.merge(x, 1, Integer::sum);
        }
        System.out.println("⑥ 두 스레드 × 2단계(읽기, 쓰기)의 실행 순서 " + orders.size() + "가지 " + orders + " → 최종 x 분포 " + finals);
        StringBuilder sb = new StringBuilder("   단계 수에 따른 순서의 수 C(2n, n):");
        for (int n : new int[]{2, 5, 10, 20, 30}) sb.append(String.format(" n=%d → %,d", n, binom(2 * n, n)));
        System.out.println(sb);
    }

    static void gen(String s, int a, int b, List<String> out) {
        if (a == 2 && b == 2) { out.add(s); return; }
        if (a < 2) gen(s + "A", a + 1, b, out);
        if (b < 2) gen(s + "B", a, b + 1, out);
    }

    static long binom(int n, int k) {
        long r = 1;
        for (int i = 1; i <= k; i++) r = r * (n - k + i) / i;
        return r;
    }
}
