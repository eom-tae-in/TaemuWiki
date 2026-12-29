import java.util.concurrent.atomic.AtomicLongArray;

/** 두 스레드가 서로 다른 칸을 올린다. 칸이 이웃인가, 멀리 떨어졌는가만 바꾼다. */
public class FalseSharing {
    static final int N = 20_000_000;
    // region run
    static double run(int slotA, int slotB) throws InterruptedException {
        AtomicLongArray counters = new AtomicLongArray(256);
        Thread a = new Thread(() -> { for (int i = 0; i < N; i++) counters.incrementAndGet(slotA); });
        Thread b = new Thread(() -> { for (int i = 0; i < N; i++) counters.incrementAndGet(slotB); });
        long t0 = System.nanoTime(); a.start(); b.start(); a.join(); b.join(); long t1 = System.nanoTime();
        if (counters.get(slotA) + counters.get(slotB) != 2L * N) throw new AssertionError();
        return (t1 - t0) / 1e6;
    }
    // endregion
    public static void main(String[] args) throws Exception {
        System.out.println("CPU " + Runtime.getRuntime().availableProcessors() + "개. 스레드 2개가 각각 " + N + "번씩 증가");
        run(64, 65); run(64, 128);
        for (int i = 1; i <= 3; i++)
            System.out.printf("%d회  이웃한 칸(8바이트 옆) %6.0fms   떨어진 칸(512바이트 옆) %6.0fms%n", i, run(64, 65), run(64, 128));
    }
}
