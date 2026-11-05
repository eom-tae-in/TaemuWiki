import java.util.*;

/**
 * 05-02 실습 — enum 심화: 필드·생성자·메서드, 상수별 몸체, 코드 조회 표, EnumSet·EnumMap
 *   java EnumDeep.java
 */
public class EnumDeep {
    // 1) 필드 + 생성자 + 메서드
    enum Coin {
        PENNY(1), NICKEL(5), DIME(10), QUARTER(25);
        private final int cents;
        Coin(int cents) { this.cents = cents; }                 // 생성자는 자동으로 private
        int cents() { return cents; }
    }

    // 2) 상수별 몸체: 상수마다 다른 동작
    enum Op {
        PLUS("+")  { int apply(int a, int b) { return a + b; } },
        MINUS("-") { int apply(int a, int b) { return a - b; } },
        TIMES("*") { int apply(int a, int b) { return a * b; } };
        private final String symbol;
        Op(String symbol) { this.symbol = symbol; }
        abstract int apply(int a, int b);                       // 모든 상수가 반드시 구현
        @Override public String toString() { return symbol; }
    }

    // 3) 외부 코드 ↔ enum: 바뀌지 않는 코드 값 + 조회 표
    enum OrderStatus {
        ORDERED("O10"), PAID("P20"), SHIPPED("S30");
        private final String code;
        private static final Map<String, OrderStatus> BY_CODE = new HashMap<>();
        static { for (OrderStatus s : values()) BY_CODE.put(s.code, s); }   // 생성자에선 못 함!
        OrderStatus(String code) { this.code = code; }
        String code() { return code; }
        static Optional<OrderStatus> fromCode(String code) { return Optional.ofNullable(BY_CODE.get(code)); }
    }

    enum Day { MON, TUE, WED, THU, FRI, SAT, SUN }

    public static void main(String[] args) {
        int total = 0;
        for (Coin c : Coin.values()) total += c.cents();
        System.out.println("동전 합계 = " + total + "센트");

        for (Op op : Op.values()) System.out.print("6 " + op + " 3 = " + op.apply(6, 3) + "   ");
        System.out.println();
        System.out.println("PLUS.getClass() = " + Op.PLUS.getClass().getName() + ", getDeclaringClass() = " + Op.PLUS.getDeclaringClass().getSimpleName());

        System.out.println("fromCode(\"P20\") = " + OrderStatus.fromCode("P20") + ", fromCode(\"X\") = " + OrderStatus.fromCode("X"));

        EnumSet<Day> weekend = EnumSet.of(Day.SAT, Day.SUN);
        EnumSet<Day> weekdays = EnumSet.complementOf(weekend);
        System.out.println("주말 = " + weekend + ", 평일 = " + weekdays + ", range(TUE,THU) = " + EnumSet.range(Day.TUE, Day.THU));
        System.out.println("EnumSet 구현 클래스 = " + weekend.getClass().getSimpleName());

        EnumMap<Day, Integer> hours = new EnumMap<>(Day.class);
        hours.put(Day.FRI, 6); hours.put(Day.MON, 8); hours.put(Day.WED, 7);
        System.out.println("EnumMap(넣은 순서와 무관, 선언 순서) = " + hours);
    }
}
