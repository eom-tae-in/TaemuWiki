import java.util.concurrent.*;

/** 일의 20%는 나눌 수 없고 80%는 나눌 수 있어요. 스레드를 늘리면 얼마나 빨라질까요? */
public class Amdahl {
    static volatile long sink;
    static long burn(long units) { long h = 17; for (long i = 0; i < units; i++) h = h * 31 + (i ^ (h >>> 7)); return h; }

    static double once(int threads) throws Exception {
        long all = 400_000_000L, serial = all / 5, part = (all - serial) / threads;
        long t = System.nanoTime();
        sink += burn(serial);
        var ts = new Thread[threads];
        for (int i = 0; i < threads; i++) { ts[i] = new Thread(() -> sink += burn(part)); ts[i].start(); }
        for (var th : ts) th.join();
        return (System.nanoTime() - t) / 1e6;
    }

    public static void main(String[] args) throws Exception {
        once(1);
        double[] best = new double[5];
        for (int n : new int[]{1, 2, 4}) { best[n] = 1e9; for (int k = 0; k < 5; k++) best[n] = Math.min(best[n], once(n)); }
        System.out.println("CPU " + Runtime.getRuntime().availableProcessors() + "개");
        for (int n : new int[]{1, 2, 4, 8, 1000}) {
            double law = 1 / (0.2 + 0.8 / n);
            System.out.printf("스레드 %4d개   법칙 %.2f배   %s%n", n, law, n <= 4 ? String.format("측정 %.2f배 (%.0f ms)", best[1] / best[n], best[n]) : "측정 안 함");
        }
    }
}
