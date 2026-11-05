import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/** 여러 스레드가 한 Random을 같이 쓰면 (대략적 비교, JMH 아님) */
public class Contention {
    static final Random SHARED = new Random();
    static volatile long sink;

    static long run(Runnable body) throws InterruptedException {
        Thread[] ts = new Thread[4];
        long t0 = System.nanoTime();
        for (int i = 0; i < ts.length; i++) { ts[i] = new Thread(body); ts[i].start(); }
        for (Thread t : ts) t.join();
        return (System.nanoTime() - t0) / 1_000_000;
    }

    public static void main(String[] args) throws Exception {
        for (int round = 1; round <= 3; round++) {
            long shared = run(() -> { long s = 0; for (int i = 0; i < 5_000_000; i++) s += SHARED.nextInt(100); sink += s; });
            long math = run(() -> { double s = 0; for (int i = 0; i < 5_000_000; i++) s += Math.random(); sink += (long) s; });
            long local = run(() -> { long s = 0; for (int i = 0; i < 5_000_000; i++) s += ThreadLocalRandom.current().nextInt(100); sink += s; });
            System.out.printf("%d회차 (스레드 4 × 500만)  공유 Random %4d ms   Math.random %4d ms   ThreadLocalRandom %3d ms%n",
                    round, shared, math, local);
        }
    }
}
