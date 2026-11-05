import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 01-05 실습 2 — 돈 계산: double vs BigDecimal vs long(원 단위)
 * 실행: java Money.java
 */
public class Money {
    public static void main(String[] args) {
        // ① 0.1달러(10센트)를 1000번 더하면 100달러여야 해요
        double d = 0;
        for (int i = 0; i < 1000; i++) d += 0.1;
        System.out.println("① double 합계      = " + d);

        BigDecimal b = BigDecimal.ZERO;
        BigDecimal tenCents = new BigDecimal("0.1");
        for (int i = 0; i < 1000; i++) b = b.add(tenCents);
        System.out.println("   BigDecimal 합계  = " + b);

        long cents = 0;
        for (int i = 0; i < 1000; i++) cents += 10;
        System.out.println("   long(센트) 합계  = " + cents + "센트 = " + cents / 100 + "." + String.format("%02d", cents % 100) + "달러");

        // ② BigDecimal을 만드는 방법에 따라 결과가 달라요
        System.out.println("② new BigDecimal(0.1)    = " + new BigDecimal(0.1));
        System.out.println("   new BigDecimal(\"0.1\")  = " + new BigDecimal("0.1"));
        System.out.println("   BigDecimal.valueOf(0.1) = " + BigDecimal.valueOf(0.1));

        // ③ 나눗셈은 반올림 규칙을 정해야 해요
        BigDecimal ten = new BigDecimal("10");
        try {
            ten.divide(new BigDecimal("3"));
        } catch (ArithmeticException e) {
            System.out.println("③ 10 ÷ 3 (규칙 없이)  → " + e.getMessage());
        }
        System.out.println("   10 ÷ 3 (소수 둘째 자리, 반올림) = " + ten.divide(new BigDecimal("3"), 2, RoundingMode.HALF_UP));

        // ④ 0.1씩 올리며 1.0에서 멈추는 반복문? (안전장치로 20번에서 끊어요)
        int count = 0;
        for (double x = 0.0; x != 1.0 && count < 20; x += 0.1) count++;
        System.out.println("④ x != 1.0 조건 반복 횟수: " + count + (count == 20 ? " (안전장치에 걸림 — 1.0을 그냥 지나쳤어요)" : ""));
    }
}
