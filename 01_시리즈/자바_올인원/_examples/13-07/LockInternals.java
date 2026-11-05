import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;
import jdk.internal.misc.Unsafe;

/**
 * 13-07 synchronized의 내부 실습 ①~⑤ (HotSpot, 64비트 리눅스)
 * 컴파일·실행: --add-exports java.base/jdk.internal.misc=ALL-UNNAMED (마크 워드를 직접 읽으려고)
 */
public class LockInternals {
    static final Unsafe U = Unsafe.getUnsafe();
    static final String EXPORTS = "--add-exports=java.base/jdk.internal.misc=ALL-UNNAMED";

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("child")) { run(args[1]); return; }
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) {
            System.out.println("① 마크 워드(객체 헤더의 첫 8바이트) 변화 — 기본 설정, 모니터 회수 주기 0.5초로 줄인 JVM");
            child("-XX:+UnlockDiagnosticVMOptions", "-XX:GuaranteedAsyncDeflationInterval=500", "states");
            System.out.println("   같은 실험, -XX:+UseCompactObjectHeaders (자바 25의 8바이트 헤더)");
            child("-XX:+UseCompactObjectHeaders", "-XX:+UnlockDiagnosticVMOptions", "-XX:GuaranteedAsyncDeflationInterval=500", "states");
        }
        if (only.isEmpty() || only.contains("2")) uncontended();
        if (only.isEmpty() || only.contains("3")) contended();
        if (only.isEmpty() || only.contains("4")) {
            System.out.println("④ 반복마다 new Object()를 만들어 synchronized (local) { count++; }");
            child("elide");
            child("-XX:-EliminateLocks", "elide");
        }
        if (only.isEmpty() || only.contains("5")) {
            System.out.println("⑤ 옛 옵션들");
            child("-XX:+UseBiasedLocking", "flag");
            child("-XX:LockingMode=1", "flag");
        }
    }

    static void child(String... a) throws Exception {
        List<String> cmd = new ArrayList<>(List.of("java", "-Dstdout.encoding=UTF-8", EXPORTS));
        cmd.addAll(Arrays.asList(a).subList(0, a.length - 1));
        cmd.addAll(List.of("-cp", System.getProperty("java.class.path"), "LockInternals", "child", a[a.length - 1]));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        new String(p.getInputStream().readAllBytes()).lines()
                .filter(l -> !l.startsWith("Picked") && !l.startsWith("openjdk version") && !l.startsWith("OpenJDK Runtime") && !l.contains("Server VM (build"))
                .forEach(l -> System.out.println("   " + l));
        p.waitFor();
    }

    static String mark(Object o) {
        long m = U.getLong(o, 0L);
        String low = switch ((int) (m & 3)) { case 1 -> "01 잠기지 않음"; case 0 -> "00 경량 잠금"; case 2 -> "10 모니터(부풀림)"; default -> "11"; };
        return String.format("0x%016x  아래 2비트 %s", m, low);
    }

    static void run(String what) throws Exception {
        switch (what) {
            case "states" -> {
                Object o = new Object();
                System.out.println("새 객체                 " + mark(o));
                int h = System.identityHashCode(o);
                System.out.println("identityHashCode " + String.format("%08x", h) + " 뒤 " + mark(o));
                synchronized (o) { System.out.println("synchronized 안(경합 없음) " + mark(o)); }
                System.out.println("빠져나온 뒤             " + mark(o));
                Thread owner = new Thread(() -> { synchronized (o) { sleep(300); } });
                owner.start(); sleep(50);
                Thread waiter = new Thread(() -> { synchronized (o) { } });
                waiter.start(); sleep(50);
                System.out.println("경합 중(한 명은 대기)    " + mark(o));
                owner.join(); waiter.join();
                System.out.println("경합이 끝난 직후         " + mark(o));
                sleep(1500);
                System.out.println("1.5초 뒤                " + mark(o) + "  · hashCode 그대로? " + (System.identityHashCode(o) == h));
                System.out.println("첫 필드의 오프셋(=헤더 크기) " + U.objectFieldOffset(F.class, "x") + "바이트");
            }
            case "elide" -> {
                long best = Long.MAX_VALUE;
                for (int r = 0; r < 5; r++) {
                    long t = System.nanoTime();
                    for (int i = 0; i < 100_000_000; i++) {
                        Object local = new Object();               // 이 메서드 밖으로 나가지 않는 객체
                        synchronized (local) { plain++; }          // 아무도 같은 락을 잡을 수 없음
                    }
                    best = Math.min(best, System.nanoTime() - t);
                }
                boolean eliminate = java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments().stream().noneMatch(s -> s.contains("-EliminateLocks"));
                System.out.printf("%-22s 1억 번, 5번 중 가장 빠른 %d ms (%.2f ns/번)%n", eliminate ? "기본(락 제거 켬)" : "-XX:-EliminateLocks", best / 1_000_000, best / 1e8);
            }
            case "flag" -> System.out.println("실행됨");
        }
    }
    static class F { int x; }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }

    // ② 경합이 없을 때의 비용
    static int plain;
    static final Object LOCK = new Object();
    static final ReentrantLock RL = new ReentrantLock();
    static final AtomicInteger AI = new AtomicInteger();
    static void uncontended() {
        int n = 100_000_000;
        String[] names = {"그냥 int++", "synchronized (LOCK) { int++ }", "ReentrantLock lock/unlock", "AtomicInteger.incrementAndGet"};
        System.out.println("② 스레드 하나, 1억 번 — 5번 중 가장 빠른 값");
        for (int k = 0; k < 4; k++) {
            long best = Long.MAX_VALUE;
            for (int r = 0; r < 5; r++) {
                plain = 0; AI.set(0);
                long t = System.nanoTime();
                switch (k) {
                    case 0 -> { for (int i = 0; i < n; i++) plain++; }
                    case 1 -> { for (int i = 0; i < n; i++) synchronized (LOCK) { plain++; } }
                    case 2 -> { for (int i = 0; i < n; i++) { RL.lock(); try { plain++; } finally { RL.unlock(); } } }
                    default -> { for (int i = 0; i < n; i++) AI.incrementAndGet(); }
                }
                best = Math.min(best, System.nanoTime() - t);
            }
            System.out.printf("   %-32s %6.2f ns/번%n", names[k], (double) best / n);
        }
    }

    // ③ 경합이 있을 때
    static void contended() throws Exception {
        int n = 10_000_000;
        String[] names = {"synchronized", "ReentrantLock", "AtomicInteger"};
        System.out.println("③ 스레드 2개가 같은 카운터를 1,000만 번씩 — 3번 중 가장 빠른 값");
        for (int k = 0; k < 3; k++) {
            long best = Long.MAX_VALUE;
            for (int r = 0; r < 3; r++) {
                plain = 0; AI.set(0);
                final int kind = k;
                CountDownLatch go = new CountDownLatch(1);
                Runnable task = () -> {
                    try { go.await(); } catch (InterruptedException e) { }
                    for (int i = 0; i < n; i++) {
                        switch (kind) {
                            case 0 -> { synchronized (LOCK) { plain++; } }
                            case 1 -> { RL.lock(); try { plain++; } finally { RL.unlock(); } }
                            default -> AI.incrementAndGet();
                        }
                    }
                };
                Thread a = new Thread(task), b = new Thread(task);
                a.start(); b.start(); sleep(20);
                long t = System.nanoTime();
                go.countDown(); a.join(); b.join();
                best = Math.min(best, System.nanoTime() - t);
            }
            System.out.printf("   %-16s %6.2f ns/번 (합계 %,d ms)%n", names[k], (double) best / (2L * n), best / 1_000_000);
        }
    }
}
