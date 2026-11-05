import java.math.*;
import java.util.*;

/** 나눗셈과 돈 나누기 */
public class Divide {
    public static void main(String[] args) {
        BigDecimal one = BigDecimal.ONE, three = new BigDecimal("3");
        try { one.divide(three); }
        catch (ArithmeticException e) { System.out.println("① 1 ÷ 3 → " + e.getMessage()); }
        System.out.println("② divide(3, 4, HALF_UP) = " + one.divide(three, 4, RoundingMode.HALF_UP)
                + ", MathContext.DECIMAL64 = " + one.divide(three, MathContext.DECIMAL64));
        System.out.println("③ 10 ÷ 4 = " + BigDecimal.TEN.divide(new BigDecimal("4")) + " (나누어떨어지면 OK)");

        // ④ 10,000원을 3명에게: 각자 3,333원이면 1원이 사라져요
        BigDecimal total = new BigDecimal("10000");
        BigDecimal each = total.divide(three, 0, RoundingMode.DOWN);
        BigDecimal remainder = total.subtract(each.multiply(three));
        List<BigDecimal> shares = new ArrayList<>(Collections.nCopies(3, each));
        for (int i = 0; i < remainder.intValue(); i++) shares.set(i, shares.get(i).add(BigDecimal.ONE));
        System.out.println("④ 10,000원 ÷ 3명: " + shares + " 합계 " + shares.stream().reduce(BigDecimal.ZERO, BigDecimal::add));

        // ⑤ 이자 계산: 계산 중엔 넉넉히, 마지막에 한 번 반올림
        BigDecimal principal = new BigDecimal("1234567"), rate = new BigDecimal("0.035");
        BigDecimal monthly = principal.multiply(rate).divide(new BigDecimal("12"), 10, RoundingMode.HALF_EVEN);
        System.out.println("⑤ 월 이자(중간값) = " + monthly + " → 원 단위 " + monthly.setScale(0, RoundingMode.HALF_UP));
    }
}
