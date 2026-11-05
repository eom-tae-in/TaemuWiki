import java.math.BigDecimal;

/**
 * 01-05 실습 1 — double의 진짜 얼굴
 * 실행: java FloatTruth.java
 */
public class FloatTruth {
    // double의 64비트를 "부호 | 지수 11비트 | 가수 52비트"로 나눠 보여줘요
    static String layout(double d) {
        String s = String.format("%64s", Long.toBinaryString(Double.doubleToRawLongBits(d))).replace(' ', '0');
        return s.charAt(0) + " | " + s.substring(1, 12) + " | " + s.substring(12);
    }

    public static void main(String[] args) {
        // ① 유명한 그 계산
        System.out.println("① 0.1 + 0.2        = " + (0.1 + 0.2));
        System.out.println("   0.1 + 0.2 == 0.3 → " + (0.1 + 0.2 == 0.3));
        System.out.println("   2.00 - 1.10      = " + (2.00 - 1.10));

        // ② 실제로 저장된 값 (BigDecimal(double)은 double을 정확히 10진수로 펼쳐 줘요)
        System.out.println("② 0.1의 실제 값       = " + new BigDecimal(0.1));
        System.out.println("   0.2의 실제 값       = " + new BigDecimal(0.2));
        System.out.println("   0.3의 실제 값       = " + new BigDecimal(0.3));
        System.out.println("   0.1 + 0.2의 실제 값 = " + new BigDecimal(0.1 + 0.2));

        // ③ 0.1의 64비트
        System.out.println("③ 0.1 = " + layout(0.1));
        System.out.printf("   16진수: 0x%016X%n", Double.doubleToRawLongBits(0.1));
        System.out.println("   0.5 = " + layout(0.5) + "   ← 2진수로 딱 떨어지는 수");

        // ④ 이웃한 double 사이의 간격(ulp)은 수가 커질수록 넓어져요
        for (double v : new double[]{1.0, 1_000_000.0, 1e16}) {
            System.out.println("④ " + v + " 근처 간격 = " + Math.ulp(v));
        }
        System.out.println("   1e16 + 1 == 1e16 → " + (1e16 + 1 == 1e16));
        System.out.println("   0.3 바로 위 double  = " + new BigDecimal(Math.nextUp(0.3)));

        // ⑤ float는 정수도 2^24 = 16,777,216부터 구멍이 생겨요
        float f = 16_777_216f;
        System.out.println("⑤ 16777216f + 1 = " + (f + 1) + ",  (float) 16777217 = " + (float) 16_777_217);
        System.out.println("   0.1f + 0.2f = " + (0.1f + 0.2f) + ",  0.1f == 0.1 → " + (0.1f == 0.1));

        // ⑥ 특수한 값들
        System.out.println("⑥ 1.0 / 0 = " + (1.0 / 0) + ",  -1.0 / 0 = " + (-1.0 / 0) + ",  0.0 / 0 = " + (0.0 / 0));
        double nan = Double.NaN;
        System.out.println("   NaN == NaN → " + (nan == nan) + ",  Double.isNaN(NaN) → " + Double.isNaN(nan));
        System.out.println("   0.0 == -0.0 → " + (0.0 == -0.0) + ",  1 / -0.0 = " + (1 / -0.0));
        System.out.println("   Double.MIN_VALUE = " + Double.MIN_VALUE + "  ← 가장 작은 '양수'예요");

        // ⑦ 실수 → 정수 변환은 넘쳐도 감기지 않고 끝에 붙어요
        System.out.println("⑦ (int) 3.99 = " + (int) 3.99 + ",  (int) -3.99 = " + (int) -3.99
                + ",  (int) 1e20 = " + (int) 1e20 + ",  (int) NaN = " + (int) Double.NaN);
        System.out.println("   Math.round(2.5) = " + Math.round(2.5) + ",  Math.round(-2.5) = " + Math.round(-2.5)
                + ",  Math.rint(2.5) = " + Math.rint(2.5));
    }
}
