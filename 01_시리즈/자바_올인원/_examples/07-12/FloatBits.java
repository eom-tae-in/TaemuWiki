/** 실수 다루기: 비교, ulp, NaN */
public class FloatBits {
    public static void main(String[] args) {
        double a = 0.1 + 0.2;
        System.out.println("① 0.1 + 0.2 = " + a + ", == 0.3? " + (a == 0.3) + ", 차이 = " + (a - 0.3));
        System.out.println("② ulp(0.3) = " + Math.ulp(0.3) + " → |a - 0.3| <= ulp? " + (Math.abs(a - 0.3) <= Math.ulp(0.3)));
        System.out.println("③ ulp(1.0) = " + Math.ulp(1.0) + ", ulp(1e16) = " + Math.ulp(1e16) + "  ← 큰 수일수록 간격이 넓어요");
        System.out.println("   1e16 + 1 == 1e16 ? " + (1e16 + 1 == 1e16));
        double nan = 0.0 / 0.0;
        System.out.println("④ 0.0/0.0 = " + nan + ", nan == nan " + (nan == nan) + ", Double.isNaN " + Double.isNaN(nan)
                + ", Double.compare(nan, nan) = " + Double.compare(nan, nan));
        System.out.println("⑤ 1.0/0 = " + (1.0 / 0) + ", -1.0/0 = " + (-1.0 / 0) + ", 1/0 (정수) → ArithmeticException");
        System.out.println("⑥ Math.sqrt(-1) = " + Math.sqrt(-1) + ", Math.fma(0.1, 10, -1) = " + Math.fma(0.1, 10, -1) + ", 0.1 * 10 - 1 = " + (0.1 * 10 - 1));
    }
}
