import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.*;

/**
 * 13-06 synchronized와 모니터 실습 ①~⑧
 */
public class SyncDemo {
    public static void main(String[] args) throws Exception {
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) whichLock();
        if (only.isEmpty() || only.contains("2")) staticVsInstance();
        if (only.isEmpty() || only.contains("3")) reentrancy();
        if (only.isEmpty() || only.contains("4")) exceptionReleases();
        if (only.isEmpty() || only.contains("5")) bytecode();
        if (only.isEmpty() || only.contains("6")) order();
        if (only.isEmpty() || only.contains("7")) barging();
        if (only.isEmpty() || only.contains("8")) stringLock();
    }

    static long race(int n, Runnable r) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<Thread> ts = new ArrayList<>();
        for (int i = 0; i < n; i++) ts.add(Thread.ofPlatform().start(() -> { try { go.await(); } catch (InterruptedException e) { } r.run(); }));
        Thread.sleep(20);
        long t = System.nanoTime();
        go.countDown();
        for (Thread th : ts) th.join();
        return (System.nanoTime() - t) / 1_000_000;
    }

    // ① 무엇을 잠그는가 — 인스턴스 메서드는 this
    static class Counter {
        int count;
        static int shared;
        synchronized void inc() { count++; }
        synchronized void incShared() { shared++; }          // ❌ static 필드를 인스턴스 락으로
    }
    static void whichLock() throws Exception {
        Counter one = new Counter();
        race(2, () -> { for (int i = 0; i < 1_000_000; i++) one.inc(); });
        List<Integer> sharedResults = new ArrayList<>();
        for (int run = 0; run < 3; run++) {
            Counter.shared = 0;
            Counter a = new Counter(), b = new Counter();
            CountDownLatch go = new CountDownLatch(1);
            Thread ta = Thread.ofPlatform().start(() -> { try { go.await(); } catch (InterruptedException e) { } for (int i = 0; i < 1_000_000; i++) a.incShared(); });
            Thread tb = Thread.ofPlatform().start(() -> { try { go.await(); } catch (InterruptedException e) { } for (int i = 0; i < 1_000_000; i++) b.incShared(); });
            go.countDown(); ta.join(); tb.join();
            sharedResults.add(Counter.shared);
        }
        System.out.println("① 같은 Counter 객체의 synchronized inc() 2스레드 × 100만 → " + one.count
                + " · 서로 다른 객체 a, b의 synchronized incShared()로 static 필드 증가 → " + sharedResults + " (기대 2000000)");
    }

    // ② static synchronized와 인스턴스 synchronized는 다른 락
    static class Both {
        synchronized void instanceWork() { sleep(200); }
        static synchronized void staticWork() { sleep(200); }
        synchronized void instanceWork2() { sleep(200); }
    }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }
    static void staticVsInstance() throws Exception {
        Both o = new Both();
        long t = System.nanoTime();
        Thread x = Thread.ofPlatform().start(o::instanceWork), y = Thread.ofPlatform().start(Both::staticWork);
        x.join(); y.join();
        long mixed = (System.nanoTime() - t) / 1_000_000;
        t = System.nanoTime();
        x = Thread.ofPlatform().start(o::instanceWork); y = Thread.ofPlatform().start(o::instanceWork2);
        x.join(); y.join();
        long same = (System.nanoTime() - t) / 1_000_000;
        System.out.println("② 200 ms짜리 메서드 둘을 동시에: 인스턴스 synchronized + static synchronized → " + mixed + " ms (동시에 실행) · 같은 객체의 인스턴스 synchronized 둘 → " + same + " ms (차례로)");
    }

    // ③ 재진입
    static class Node {
        synchronized int depth(int n) { return n == 0 ? 0 : 1 + depth(n - 1); }
        synchronized String outer() { return "outer → " + inner(); }
        synchronized String inner() { return "inner (락 보유: " + Thread.holdsLock(this) + ")"; }
    }
    static void reentrancy() throws Exception {
        Node n = new Node();
        ReentrantLock rl = new ReentrantLock();
        rl.lock(); rl.lock(); rl.lock();
        int holds = rl.getHoldCount();
        rl.unlock(); rl.unlock(); rl.unlock();
        System.out.println("③ synchronized 재귀 1,000단계 → " + n.depth(1000) + " · synchronized 안에서 같은 객체의 synchronized 호출 → " + n.outer()
                + " · ReentrantLock 세 번 lock → getHoldCount " + holds);
    }

    // ④ 예외가 나도 락은 풀려요
    static void exceptionReleases() throws Exception {
        Object lock = new Object();
        Thread t = Thread.ofPlatform().start(() -> { synchronized (lock) { sleep(100); throw new IllegalStateException("터짐"); } });
        t.setUncaughtExceptionHandler((th, e) -> { });
        Thread.sleep(20);
        long s = System.nanoTime();
        synchronized (lock) { }
        System.out.printf("④ synchronized 안에서 예외가 난 스레드 → 그 뒤 main이 %d ms 기다리고 락을 얻음 (예외 때 락이 풀림)%n", (System.nanoTime() - s) / 1_000_000);
        t.join();
    }

    // ⑤ 바이트코드
    static class Shapes {
        int x;
        synchronized void method() { x++; }
        void block() { synchronized (this) { x++; } }
    }
    static void bytecode() throws Exception {
        Process p = new ProcessBuilder("javap", "-c", "-v", "-p", "-cp", System.getProperty("java.class.path"), "SyncDemo$Shapes").redirectErrorStream(true).start();
        List<String> lines = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked")).toList();
        p.waitFor();
        System.out.println("⑤ javap -v");
        boolean inMethod = false, inBlock = false;
        for (String l : lines) {
            String t = l.trim();
            if (t.startsWith("synchronized void method()")) { inMethod = true; System.out.println("   synchronized void method()"); continue; }
            if (t.startsWith("void block()")) { inMethod = false; inBlock = true; System.out.println("   void block()"); continue; }
            if (inMethod && t.startsWith("flags:")) System.out.println("      " + t);
            if (inBlock && (t.matches("\\d+: .*") || t.startsWith("Exception table") || t.matches("\\d+\\s+\\d+\\s+\\d+\\s+\\w+.*"))) System.out.println("      " + t);
            if (inBlock && t.startsWith("LineNumberTable")) break;
        }
    }

    // ⑥ 줄 선 순서대로 들어갈까?
    static void order() throws Exception {
        for (int mode = 0; mode < 2; mode++) {
            List<String> runs = new ArrayList<>();
            for (int run = 0; run < 4; run++) {
                Object mon = new Object();
                ReentrantLock fair = new ReentrantLock(true);
                List<Integer> got = Collections.synchronizedList(new ArrayList<>());
                List<Thread> ts = new ArrayList<>();
                final int m = mode;
                if (m == 0) { synchronized (mon) { arrive(ts, got, i -> { synchronized (mon) { got.add(i); } }); } }
                else { fair.lock(); try { arrive(ts, got, i -> { fair.lock(); try { got.add(i); } finally { fair.unlock(); } }); } finally { fair.unlock(); } }
                for (Thread th : ts) th.join();
                runs.add(got.toString().replace(" ", ""));
            }
            System.out.println((mode == 0 ? "⑥ T0→T4 순서로 줄 선 뒤 synchronized 락이 풀리면 들어간 순서 " : "   ReentrantLock(true) (공정 모드)                    ") + String.join(" ", runs));
        }
    }
    interface Body { void run(int i); }
    static void arrive(List<Thread> ts, List<Integer> got, Body body) throws Exception {
        for (int i = 0; i < 5; i++) {
            final int id = i;
            Thread t = Thread.ofPlatform().start(() -> body.run(id));
            ts.add(t);
            while (t.getState() != Thread.State.BLOCKED && t.getState() != Thread.State.WAITING) Thread.onSpinWait();   // 줄을 확실히 서게
            Thread.sleep(5);
        }
    }

    // ⑦ 공정함의 값 — 4스레드가 0.3초 동안 락을 잡았다 놓기
    static void barging() throws Exception {
        String[] names = {"synchronized", "ReentrantLock(false)", "ReentrantLock(true) 공정"};
        System.out.println("⑦ 4스레드가 0.3초 동안 락 안에서 짧은 일(약 1 μs)을 반복 — 총 횟수 · 스레드별 횟수");
        for (int mode = 0; mode < 3; mode++) {
            Object mon = new Object();
            ReentrantLock lock = new ReentrantLock(mode == 2);
            final int m = mode;
            long[] perThread = new long[4];
            volatile_stop = false;
            List<Thread> ts = new ArrayList<>();
            for (int t = 0; t < 4; t++) {
                final int id = t;
                ts.add(Thread.ofPlatform().start(() -> {
                    long n = 0;
                    while (!volatile_stop) {
                        if (m == 0) { synchronized (mon) { spin(300); } }
                        else { lock.lock(); try { spin(300); } finally { lock.unlock(); } }
                        n++;
                    }
                    perThread[id] = n;
                }));
            }
            Thread.sleep(300);
            volatile_stop = true;
            for (Thread t : ts) t.join();
            long total = Arrays.stream(perThread).sum();
            System.out.printf("   %-26s 총 %,10d번 · 스레드별 %s%n", names[m], total, Arrays.stream(perThread).mapToObj(v -> String.format("%,d", v)).toList());
        }
    }
    static volatile boolean volatile_stop;
    static long spin(long n) { long x = 0; for (long i = 0; i < n; i++) x += i; return x; }

    // ⑧ 문자열 리터럴을 락으로 쓰면
    static class ModuleA { static void work() { synchronized ("LOCK") { sleep(300); } } }
    static class ModuleB { static long work() { long s = System.nanoTime(); synchronized ("LOCK") { } return (System.nanoTime() - s) / 1_000_000; } }
    static void stringLock() throws Exception {
        Thread a = Thread.ofPlatform().start(ModuleA::work);
        Thread.sleep(20);
        long waited = ModuleB.work();
        a.join();
        Integer i1 = 100, i2 = 100;
        System.out.println("⑧ 서로 관계없는 ModuleA·ModuleB가 synchronized (\"LOCK\") → B가 " + waited + " ms 기다림 (같은 문자열 = 같은 객체: " + ("LOCK" == "LOCK") + ")"
                + " · Integer 100 두 개도 같은 객체: " + (i1 == i2));
    }
}
