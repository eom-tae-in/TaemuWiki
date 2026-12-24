import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 같은 숫자를 여러 스레드가 올릴 때 1초에 몇 번 올리는지 재요. 짧게 재는 비교라 경향만 보세요. */
public class Counters {
    static double perSecond(int threads, Runnable step) throws Exception {
        var go = new CountDownLatch(1);
        var stop = new AtomicBoolean();
        var done = new LongAdder();
        var ts = new Thread[threads];
        for (int i = 0; i < threads; i++) {
            ts[i] = new Thread(() -> {
                try { go.await(); } catch (InterruptedException e) { return; }
                long n = 0;
                while (!stop.get()) { for (int k = 0; k < 1000; k++) step.run(); n += 1000; }
                done.add(n);
            });
            ts[i].start();
        }
        long t0 = System.nanoTime();
        go.countDown(); Thread.sleep(400); stop.set(true);
        for (var t : ts) t.join();
        return done.sum() / ((System.nanoTime() - t0) / 1e9) / 1e6;
    }
    static synchronized void lockAdd() { locked++; }
    static long locked;

    public static void main(String[] args) throws Exception {
        for (int warm = 0; warm < 3; warm++) for (int t : new int[]{1, 4}) measure(t, false);
        for (int t : new int[]{1, 2, 4}) measure(t, true);
    }
    static void measure(int threads, boolean print) throws Exception {
        var atomic = new AtomicLong(); var adder = new LongAdder();
        double a = perSecond(threads, atomic::incrementAndGet);
        double b = perSecond(threads, adder::increment);
        double c = perSecond(threads, Counters::lockAdd);
        if (print) System.out.printf("스레드 %d개: AtomicLong %4.0f, LongAdder %4.0f, synchronized %4.0f (백만 번/초)%n", threads, a, b, c);
    }
}
