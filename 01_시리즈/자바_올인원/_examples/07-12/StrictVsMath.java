import java.util.SplittableRandom;

/** Math vs StrictMath: 결과가 다를 수 있을까? 속도는? */
public class StrictVsMath {
    public static void main(String[] args) {
        SplittableRandom r = new SplittableRandom(42);
        int n = 5_000_000, diffSin = 0, diffExp = 0, diffPow = 0;
        double[] xs = new double[n];
        for (int i = 0; i < n; i++) xs[i] = r.nextDouble(-1000, 1000);
        for (double x : xs) {
            if (Math.sin(x) != StrictMath.sin(x)) diffSin++;
            if (Math.exp(x / 100) != StrictMath.exp(x / 100)) diffExp++;
            if (Math.pow(Math.abs(x), 0.37) != StrictMath.pow(Math.abs(x), 0.37)) diffPow++;
        }
        System.out.printf("값이 다른 경우 (%,d개 중): sin %,d   exp %,d   pow %,d%n", n, diffSin, diffExp, diffPow);

        for (int round = 1; round <= 3; round++) {
            double s1 = 0, s2 = 0;
            long t0 = System.nanoTime(); for (double x : xs) s1 += Math.sin(x);       long t1 = System.nanoTime();
            for (double x : xs) s2 += StrictMath.sin(x); long t2 = System.nanoTime();
            System.out.printf("%d회차 sin 500만 번: Math %3d ms, StrictMath %3d ms%n", round, (t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000);
        }
    }
}
