import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 스레드 넷이 저마다 2백만 번 더해요. 맞는 답은 8,000,000이에요. */
public class Counters {
    static int plain; static volatile int vol; static int locked; static final Object LOCK = new Object();
    static final AtomicInteger atomic = new AtomicInteger(); static final LongAdder adder = new LongAdder();

    static void run(String name, Runnable one, java.util.function.LongSupplier result) throws Exception {
        for (int warm = 0; warm < 20_000; warm++) one.run();
        long before = result.getAsLong(), t = System.nanoTime();
        var ts = new Thread[4];
        for (int i = 0; i < 4; i++) { ts[i] = new Thread(() -> { for (int k = 0; k < 2_000_000; k++) one.run(); }); ts[i].start(); }
        for (var th : ts) th.join();
        System.out.printf("%-14s 결과 %,10d   %4d ms%n", name, result.getAsLong() - before, (System.nanoTime() - t) / 1_000_000);
    }

    public static void main(String[] args) throws Exception {
        run("그냥 ++", () -> plain++, () -> plain);
        run("volatile ++", () -> vol++, () -> vol);
        run("synchronized", () -> { synchronized (LOCK) { locked++; } }, () -> locked);
        run("AtomicInteger", atomic::incrementAndGet, atomic::get);
        run("LongAdder", adder::increment, adder::sum);
    }
}
