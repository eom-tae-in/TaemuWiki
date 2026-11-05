import java.io.*;
import java.net.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;

/**
 * 13-04 스레드 제어 실습 ①~⑦
 */
public class ControlDemo {
    public static void main(String[] args) throws Exception {
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) sleepAccuracy();
        if (only.isEmpty() || only.contains("2")) joins();
        if (only.isEmpty() || only.contains("3")) interruptBasics();
        if (only.isEmpty() || only.contains("4")) swallow();
        if (only.isEmpty() || only.contains("5")) flagVsInterrupt();
        if (only.isEmpty() || only.contains("6")) whoWakes();
        if (only.isEmpty() || only.contains("7")) stop();
    }

    // ① sleep은 "적어도"
    static void sleepAccuracy() throws Exception {
        StringBuilder sb = new StringBuilder("① sleep(n) 100번의 실제 시간(평균/최대):");
        for (long ms : new long[]{0, 1, 10}) {
            long sum = 0, max = 0;
            for (int i = 0; i < 100; i++) {
                long t = System.nanoTime();
                Thread.sleep(ms);
                long d = System.nanoTime() - t; sum += d; max = Math.max(max, d);
            }
            sb.append(String.format(" sleep(%d) → %.3f / %.3f ms ·", ms, sum / 100 / 1e6, max / 1e6));
        }
        Object lock = new Object();
        Thread holder = new Thread(() -> { synchronized (lock) { try { Thread.sleep(300); } catch (InterruptedException e) { } } });
        holder.start(); Thread.sleep(50);
        long t = System.nanoTime();
        synchronized (lock) { }
        System.out.println(sb + String.format(" 락을 쥔 채 sleep(300)한 스레드 때문에 main이 %d ms 기다림", (System.nanoTime() - t) / 1_000_000));
        holder.join();
    }

    // ② join
    static int result;
    static void joins() throws Exception {
        Thread worker = new Thread(() -> { try { Thread.sleep(300); } catch (InterruptedException e) { } result = 42; });
        worker.start();
        long t = System.nanoTime();
        boolean done = worker.join(Duration.ofMillis(100));                   // 자바 19
        long waited = (System.nanoTime() - t) / 1_000_000;
        System.out.print("② join(100 ms) → " + waited + " ms 만에 돌아옴, 끝났나? " + done + " (isAlive " + worker.isAlive() + ")");
        worker.join();
        System.out.println(" · join() 뒤 result = " + result);
        Thread self = new Thread(() -> {
            try { long s = System.nanoTime(); Thread.currentThread().join(200); System.out.printf("   자기 자신을 join(200) → %d ms 기다리고 돌아옴 (시간 없이 join()하면 영원히)%n", (System.nanoTime() - s) / 1_000_000); }
            catch (InterruptedException e) { }
        });
        self.start(); self.join();
    }

    // ③ 인터럽트 표시
    static void interruptBasics() throws Exception {
        Thread t = Thread.currentThread();
        t.interrupt();
        boolean a = t.isInterrupted(), b = t.isInterrupted(), c = Thread.interrupted(), d = Thread.interrupted();
        System.out.println("③ interrupt() 뒤: isInterrupted " + a + ", 또 " + b + " · Thread.interrupted() " + c + ", 또 " + d + " (static 버전은 읽으면서 지워요)");
        t.interrupt();
        long s = System.nanoTime();
        try { Thread.sleep(5_000); } catch (InterruptedException e) {
            System.out.printf("   표시가 켜진 채 sleep(5초) → %.2f ms 만에 InterruptedException, catch 안에서 isInterrupted = %s (예외를 던지며 지웠어요)%n",
                    (System.nanoTime() - s) / 1e6, t.isInterrupted());
        }
        Thread busy = new Thread(() -> { long x = 0; for (long i = 0; i < 3_000_000_000L; i++) x += i; System.out.print(""); });
        busy.start(); Thread.sleep(50);
        s = System.nanoTime();
        busy.interrupt();
        busy.join();
        System.out.printf("   계산만 하는(표시를 안 보는) 스레드에 interrupt() → 무시하고 %d ms 뒤 스스로 끝남%n", (System.nanoTime() - s) / 1_000_000);
    }

    // ④ InterruptedException을 삼키면
    static void swallow() throws Exception {
        for (boolean restore : new boolean[]{false, true}) {
            AtomicInteger loops = new AtomicInteger();
            Thread w = new Thread(() -> {
                while (!Thread.currentThread().isInterrupted()) {
                    loops.incrementAndGet();
                    try { Thread.sleep(50); }
                    catch (InterruptedException e) {
                        if (restore) Thread.currentThread().interrupt();       // ✅ 표시를 되살림
                        // ❌ restore == false: 아무것도 안 함(삼킴)
                    }
                }
            });
            w.setDaemon(true);
            w.start(); Thread.sleep(120);
            int before = loops.get();
            long s = System.nanoTime();
            w.interrupt();
            w.join(1000);
            System.out.printf("④ %s → interrupt() 후 1초: %s (그 사이 반복 %d번 더)%n",
                    restore ? "catch에서 Thread.currentThread().interrupt()" : "catch에서 삼킴                         ",
                    w.isAlive() ? "아직 돌고 있음" : String.format("%.1f ms 만에 멈춤", (System.nanoTime() - s) / 1e6), loops.get() - before);
        }
    }

    // ⑤ volatile 깃발 vs 인터럽트 — 멈추기까지 걸린 시간
    static volatile boolean running = true;
    static void flagVsInterrupt() throws Exception {
        Thread flagged = new Thread(() -> { while (running) { try { Thread.sleep(1000); } catch (InterruptedException e) { return; } } });
        flagged.start(); Thread.sleep(100);
        long s = System.nanoTime(); running = false; flagged.join();
        long flagMs = (System.nanoTime() - s) / 1_000_000;
        Thread interrupted = new Thread(() -> { while (!Thread.currentThread().isInterrupted()) { try { Thread.sleep(1000); } catch (InterruptedException e) { return; } } });
        interrupted.start(); Thread.sleep(100);
        s = System.nanoTime(); interrupted.interrupt(); interrupted.join();
        System.out.printf("⑤ 1초씩 자며 일하는 스레드 멈추기: volatile 깃발 → %d ms · interrupt() → %.2f ms%n", flagMs, (System.nanoTime() - s) / 1e6);
    }

    // ⑥ 인터럽트로 깨우는 기다림, 못 깨우는 기다림
    static void whoWakes() throws Exception {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("Thread.sleep", tryWake(() -> Thread.sleep(10_000)));
        Object m = new Object();
        r.put("Object.wait", tryWake(() -> { synchronized (m) { m.wait(); } }));
        BlockingQueue<Integer> q = new ArrayBlockingQueue<>(1);
        r.put("BlockingQueue.take", tryWake(q::take));
        ReentrantLock rl = new ReentrantLock();
        rl.lock();
        r.put("ReentrantLock.lock", tryWake(() -> { rl.lock(); rl.unlock(); }));
        r.put("ReentrantLock.lockInterruptibly", tryWake(() -> { rl.lockInterruptibly(); rl.unlock(); }));
        rl.unlock();
        synchronized (m) { r.put("synchronized 입구", tryWakeSync(m)); }
        try (ServerSocket ss = new ServerSocket(0); Socket c = new Socket("127.0.0.1", ss.getLocalPort()); Socket p = ss.accept()) {
            r.put("Socket.getInputStream().read (플랫폼 스레드)", tryWake(() -> c.getInputStream().read()));
        }
        try (ServerSocket ss = new ServerSocket(0); Socket c = new Socket("127.0.0.1", ss.getLocalPort()); Socket p = ss.accept()) {
            r.put("Socket.getInputStream().read (가상 스레드)", tryWakeVirtual(() -> c.getInputStream().read()));
        }
        try (var server = java.nio.channels.ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
             var ch = java.nio.channels.SocketChannel.open(server.getLocalAddress()); var p = server.accept()) {
            r.put("SocketChannel.read", tryWake(() -> ch.read(java.nio.ByteBuffer.allocate(8))));
        }
        System.out.println("⑥ 기다리는 스레드에 interrupt()를 부르면");
        r.forEach((k, v) -> System.out.printf("   %-44s → %s%n", k, v));
    }

    interface Wait { void run() throws Exception; }

    static String tryWake(Wait w) throws Exception { return wake(Thread.ofPlatform().unstarted(() -> body(w)), w); }
    static String tryWakeVirtual(Wait w) throws Exception { return wake(Thread.ofVirtual().unstarted(() -> body(w)), w); }
    static final ThreadLocal<String> unused = new ThreadLocal<>();
    static final Map<Thread, String> outcome = new ConcurrentHashMap<>();

    static void body(Wait w) {
        try { w.run(); outcome.put(Thread.currentThread(), "정상 반환"); }
        catch (Exception e) { outcome.put(Thread.currentThread(), e.getClass().getSimpleName()); }
    }

    static String wake(Thread t, Wait w) throws Exception {
        t.setDaemon(t.isVirtual() || true);
        t.start(); Thread.sleep(100);
        long s = System.nanoTime();
        t.interrupt();
        t.join(500);
        if (t.isAlive()) return "0.5초 뒤에도 기다림 (" + t.getState() + ")";
        return String.format("%.2f ms 만에 %s", (System.nanoTime() - s) / 1e6, outcome.get(t));
    }

    static String tryWakeSync(Object m) throws Exception {
        Thread t = new Thread(() -> { synchronized (m) { } });
        t.setDaemon(true);
        t.start(); Thread.sleep(100);
        t.interrupt(); t.join(500);
        return t.isAlive() ? "0.5초 뒤에도 기다림 (" + t.getState() + ", 인터럽트 표시 " + t.isInterrupted() + ")" : "끝남";
    }

    // ⑦ stop()
    @SuppressWarnings("removal")
    static void stop() {
        Thread t = new Thread(() -> { });
        try { t.stop(); } catch (UnsupportedOperationException e) { System.out.println("⑦ Thread.stop() → " + e.getClass().getSimpleName()); }
    }
}
