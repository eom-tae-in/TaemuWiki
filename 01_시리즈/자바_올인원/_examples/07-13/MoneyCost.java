import java.math.BigDecimal;

/** 금액 1,000만 번 더하기: double vs long(원) vs BigDecimal (대략적 비교) */
public class MoneyCost {
    public static void main(String[] args) {
        for (int round = 1; round <= 3; round++) {
            long t0 = System.nanoTime();
            double d = 0; for (int i = 0; i < 10_000_000; i++) d += 0.10;
            long t1 = System.nanoTime();
            long cents = 0; for (int i = 0; i < 10_000_000; i++) cents = Math.addExact(cents, 10);
            long t2 = System.nanoTime();
            BigDecimal b = BigDecimal.ZERO, ten = new BigDecimal("0.10");
            for (int i = 0; i < 10_000_000; i++) b = b.add(ten);
            long t3 = System.nanoTime();
            System.out.printf("%d회차  double %4d ms (%s)   long %3d ms (%d.%02d)   BigDecimal %4d ms (%s)%n", round,
                    (t1 - t0) / 1_000_000, d, (t2 - t1) / 1_000_000, cents / 100, cents % 100, (t3 - t2) / 1_000_000, b);
        }
    }
}
