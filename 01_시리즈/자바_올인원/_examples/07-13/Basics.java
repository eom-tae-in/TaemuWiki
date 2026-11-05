import java.math.BigDecimal;
import java.util.*;

/** BigDecimal = 정수(unscaledValue) × 10^(-scale) */
public class Basics {
    static String anatomy(BigDecimal d) {
        return String.format("%-22s unscaled=%-6s scale=%d precision=%d", d, d.unscaledValue(), d.scale(), d.precision());
    }
    public static void main(String[] args) {
        System.out.println("① " + anatomy(new BigDecimal("12.30")));
        System.out.println("   " + anatomy(new BigDecimal("12.3")));
        System.out.println("   " + anatomy(new BigDecimal("1E+3")));

        // ② 만드는 방법에 따라 값이 다르다
        System.out.println("② new BigDecimal(0.1)        = " + new BigDecimal(0.1));
        System.out.println("   BigDecimal.valueOf(0.1)    = " + BigDecimal.valueOf(0.1));
        System.out.println("   new BigDecimal(\"0.1\")      = " + new BigDecimal("0.1"));

        // ③ double로 계산 vs BigDecimal로 계산
        double d = 0;
        BigDecimal b = BigDecimal.ZERO;
        for (int i = 0; i < 10; i++) { d += 0.1; b = b.add(new BigDecimal("0.1")); }
        System.out.println("③ 0.1을 10번: double " + d + ", BigDecimal " + b);

        // ④ equals는 scale까지, compareTo는 값만
        BigDecimal x = new BigDecimal("2.0"), y = new BigDecimal("2.00");
        System.out.println("④ 2.0 equals 2.00 ? " + x.equals(y) + ", compareTo = " + x.compareTo(y)
                + ", HashSet 크기 " + new HashSet<>(List.of(x, y)).size() + ", TreeSet 크기 " + new TreeSet<>(List.of(x, y)).size());
        System.out.println("   stripTrailingZeros 후 equals ? " + x.stripTrailingZeros().equals(y.stripTrailingZeros()));

        // ⑤ toString은 지수 표기를 쓸 수 있어요
        BigDecimal hundred = new BigDecimal("100").stripTrailingZeros();
        System.out.println("⑤ 100.stripTrailingZeros() toString=" + hundred + ", toPlainString=" + hundred.toPlainString()
                + ", 0.0000001 → " + new BigDecimal("0.0000001") + " / " + new BigDecimal("0.0000001").toPlainString());

        // ⑥ 불변: 결과를 받아야 해요
        BigDecimal price = new BigDecimal("1000");
        price.add(new BigDecimal("500"));
        System.out.println("⑥ price.add(500) 후 price = " + price + "  ← 결과를 버림(07-01과 같은 함정)");
    }
}
