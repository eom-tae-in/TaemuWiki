import java.util.concurrent.*;

/** 일 하나를 여러 스레드로 나눠요. 전체의 10%는 나눌 수 없는 일이에요.   java Split.java 스레드수…   코어 수보다 많이 나눠도 소용없어요 */
class Split {
    static double spin(long rounds) { double x = 1; for (long k = 0; k < rounds; k++) x = Math.sqrt(x + k); return x; }

    static double once(int threads, long rounds) throws Exception {
        long t = System.nanoTime(); double keep = spin(rounds / 10);                    // 혼자 해야 하는 10%
        try (var many = Executors.newFixedThreadPool(threads)) { for (int k = 0; k < threads; k++) many.submit(() -> spin(rounds * 9 / 10 / threads)); }
        return keep < 0 ? 0 : (System.nanoTime() - t) / 1e6;
    }

    public static void main(String[] a) throws Exception {
        long rounds = 300_000_000L; for (int k = 0; k < 2; k++) once(1, rounds);          // 몸풀기
        double one = 0;
        for (String s : a) {
            int n = Integer.parseInt(s); double best = 1e9; for (int k = 0; k < 5; k++) best = Math.min(best, once(n, rounds)); if (one == 0) one = best;
            System.out.printf("스레드 %d개: %.0fms, %.2f배 (식으로는 %.2f배)%n", n, best, one / best, 1 / (0.1 + 0.9 / n));
        }
    }
}
