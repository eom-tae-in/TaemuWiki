import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 13-02 스레드 만들기 실습 ①~⑧ (③의 메모리는 리눅스 /proc/self/status로 재요)
 */
public class ThreadDemo {
    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("child")) { child(args[1]); return; }
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) startVsRun();
        if (only.isEmpty() || only.contains("2")) ways();
        if (only.isEmpty() || only.contains("3")) cost();
        if (only.isEmpty() || only.contains("4")) daemon();
        if (only.isEmpty() || only.contains("5")) uncaught();
        if (only.isEmpty() || only.contains("6")) inherit();
        if (only.isEmpty() || only.contains("7")) {                          // JIT 상태에 덜 흔들리게 새 JVM에서
            Process p = new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "ThreadDemo", "child", "stack")
                    .redirectErrorStream(true).start();
            new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked")).forEach(System.out::println);
            p.waitFor();
        }
    }

    // ① start()와 run()
    static void startVsRun() throws Exception {
        Thread t = new Thread(() -> System.out.println("   run 안: 지금 스레드 = " + Thread.currentThread().getName()), "worker");
        System.out.println("① t.run() 직접 호출:");
        t.run();
        System.out.println("   t.start() 호출:");
        t.start();
        t.join();
        try { t.start(); } catch (IllegalThreadStateException e) { System.out.println("   끝난 스레드에 다시 start() → " + e.getClass().getSimpleName()); }
    }

    // ② 만드는 방법들
    static class MyThread extends Thread {
        @Override public void run() { System.out.println("   Thread 상속: " + info()); }
    }
    static String info() {
        Thread c = Thread.currentThread();
        return "이름=\"" + c.getName() + "\" id=" + c.threadId() + " virtual=" + c.isVirtual() + " daemon=" + c.isDaemon();
    }
    static void ways() throws Exception {
        System.out.println("② 만드는 방법 (main: " + info() + ")");
        Thread a = new MyThread(); a.start(); a.join();
        Thread b = new Thread(() -> System.out.println("   Runnable 람다: " + info())); b.start(); b.join();
        Thread c = Thread.ofPlatform().name("worker-", 0).start(() -> System.out.println("   Thread.ofPlatform(): " + info())); c.join();
        Thread d = Thread.ofVirtual().start(() -> System.out.println("   Thread.ofVirtual(): " + info())); d.join();
        ThreadFactory f = Thread.ofPlatform().name("pool-w-", 1).daemon().factory();
        Thread e1 = f.newThread(() -> System.out.println("   ThreadFactory: " + info()));
        Thread e2 = f.newThread(() -> { });
        e1.start(); e1.join();
        System.out.println("   같은 팩토리의 다음 스레드 이름 = " + e2.getName() + " · 시작 전 상태 = " + e2.getState());
    }

    // ③ 스레드 하나의 값 — 만드는 시간과 메모리
    static long rssKiB() throws Exception {
        for (String l : Files.readAllLines(Path.of("/proc/self/status")))
            if (l.startsWith("VmRSS:")) return Long.parseLong(l.replaceAll("\\D+", ""));
        return -1;
    }
    static void cost() throws Exception {
        String cp = System.getProperty("java.class.path");
        System.out.println("③ 잠든 스레드 N개를 만들어 두기 (각각 새 JVM)");
        for (String kind : new String[]{"platform", "virtual"}) {
            Process p = new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-cp", cp, "ThreadDemo", "child", kind).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked")).reduce("", (x, y) -> x + y);
            p.waitFor();
            System.out.println("   " + out);
        }
    }

    static void child(String kind) throws Exception {
        switch (kind) {
            case "platform", "virtual" -> {
                int n = kind.equals("platform") ? 2_000 : 100_000;
                CountDownLatch started = new CountDownLatch(n), release = new CountDownLatch(1);
                Thread.Builder builder = kind.equals("platform") ? Thread.ofPlatform() : Thread.ofVirtual();
                System.gc();
                long rss0 = rssKiB();
                long t = System.nanoTime();
                List<Thread> ts = new ArrayList<>(n);
                for (int i = 0; i < n; i++) ts.add(builder.start(() -> { started.countDown(); try { release.await(); } catch (InterruptedException e) { } }));
                started.await();
                long us = (System.nanoTime() - t) / 1000;
                long rss1 = rssKiB();
                release.countDown();
                for (Thread th : ts) th.join();
                System.out.printf("%-8s %,7d개: 만들고 출발까지 %,d ms(하나에 %.1f μs) · RSS +%,d MiB(하나에 %.1f KiB)",
                        kind, n, us / 1000, (double) us / n, (rss1 - rss0) / 1024, (double) (rss1 - rss0) / n);
            }
            case "daemon", "user" -> {                                         // ④
                Thread t = new Thread(() -> {
                    try { Thread.sleep(2000); System.out.println("   작업 끝"); }
                    catch (InterruptedException e) { }
                    finally { System.out.println("   finally 실행됨"); }
                });
                t.setDaemon(kind.equals("daemon"));
                t.start();
                System.out.println("   main 끝 (" + kind + " 스레드는 2초 일하는 중)");
            }
            case "stack" -> stackSize();
            case "uncaught" -> {                                               // ⑤
                Thread t = new Thread(() -> { throw new IllegalStateException("터짐"); }, "worker-1");
                t.start();
                t.join();
                System.out.println("main은 계속: worker-1 상태 = " + t.getState());
            }
        }
    }

    // ④ 데몬 스레드
    static void daemon() throws Exception {
        String cp = System.getProperty("java.class.path");
        System.out.println("④ main이 끝날 때 2초짜리 일을 하는 스레드가 있으면");
        for (String kind : new String[]{"user", "daemon"}) {
            long t = System.nanoTime();
            Process p = new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-cp", cp, "ThreadDemo", "child", kind).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked")).reduce((x, y) -> x + " /" + y).orElse("");
            p.waitFor();
            System.out.printf("   %s 스레드: JVM이 %d ms 만에 종료 · 출력:%s%n", kind.equals("user") ? "일반(user)" : "데몬", (System.nanoTime() - t) / 1_000_000, out.substring(2));
        }
        try { Thread.ofVirtual().unstarted(() -> { }).setDaemon(false); }
        catch (IllegalArgumentException e) { System.out.println("   가상 스레드에 setDaemon(false) → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
    }

    // ⑤ 잡히지 않은 예외
    static void uncaught() throws Exception {
        String cp = System.getProperty("java.class.path");
        Process p = new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp", cp, "ThreadDemo", "child", "uncaught").redirectErrorStream(true).start();
        List<String> lines = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked")).toList();
        int code = p.waitFor();
        System.out.println("⑤ 다른 스레드에서 예외가 터지면 → " + lines.get(0) + " / " + lines.get(lines.size() - 1) + " · 종료 코드 " + code);
        AtomicReference<String> caught = new AtomicReference<>();
        Thread t = Thread.ofPlatform().name("worker-2").uncaughtExceptionHandler((th, ex) -> caught.set(th.getName() + "에서 " + ex.getMessage()))
                .start(() -> { throw new IllegalStateException("또 터짐"); });
        t.join();
        System.out.println("   uncaughtExceptionHandler로 받기 → " + caught.get());
        ExecutorService ex = Executors.newSingleThreadExecutor();
        Future<?> f = ex.submit(() -> { throw new IllegalStateException("submit 안에서 터짐"); });
        Thread.sleep(100);
        System.out.print("   ExecutorService.submit 안에서 터지면 → 아무 출력 없음, ");
        try { f.get(); } catch (ExecutionException e) { System.out.println("get()에서야 " + e.getCause().getMessage()); }
        ex.shutdown();
    }

    // ⑥ 새 스레드가 물려받는 것
    static void inherit() throws Exception {
        AtomicReference<String> r = new AtomicReference<>();
        Thread parent = Thread.ofPlatform().daemon().name("parent").start(() -> {
            Thread.currentThread().setPriority(8);
            Thread child = new Thread(() -> { });
            r.set("daemon=" + child.isDaemon() + " priority=" + child.getPriority() + " group=" + child.getThreadGroup().getName() + " name=" + child.getName());
        });
        parent.join();
        System.out.println("⑥ 데몬·우선순위 8인 스레드가 new Thread()로 만든 자식 → " + r.get());
    }

    // ⑦ 스택 크기와 재귀 깊이
    static int depth;
    static void dive() { depth++; dive(); }
    static void stackSize() throws Exception {
        StringBuilder sb = new StringBuilder("⑦ 스택 크기별 재귀 깊이(StackOverflowError까지):");
        for (long size : new long[]{256 << 10, 1 << 20, 8 << 20}) {
            int[] best = {0};
            Thread t = Thread.ofPlatform().stackSize(size).start(() -> {
                for (int i = 0; i < 3; i++) { depth = 0; try { dive(); } catch (StackOverflowError e) { best[0] = Math.max(best[0], depth); } }
            });
            t.join();
            sb.append(String.format(" %s → %,d", size >= 1 << 20 ? (size >> 20) + " MiB" : (size >> 10) + " KiB", best[0]));
        }
        System.out.println(sb + " · main 스레드(기본 -Xss) → " + mainDepth());
    }
    static int mainDepth() { int best = 0; for (int i = 0; i < 3; i++) { depth = 0; try { dive(); } catch (StackOverflowError e) { best = Math.max(best, depth); } } return best; }
}
