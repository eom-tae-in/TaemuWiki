package shop;

import java.time.*;

/** 회원 10% 할인(원 미만은 버림), 주말에는 회원 추가 20%p 할인. */
public class PriceCalculator {
    public record Receipt(long listPrice, long discount, long total) { }

    private final Clock clock;
    public PriceCalculator(Clock clock) { this.clock = clock; }

    public long finalPrice(long price, boolean member) {
        if (price < 0) throw new IllegalArgumentException("가격은 0 이상");
        if (!member) return price;
        DayOfWeek day = LocalDate.now(clock).getDayOfWeek();
        int percent = (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) ? 70 : 90;
        return price * percent / 100;
    }
    public Receipt receipt(long price, boolean member) {
        long total = finalPrice(price, member);
        return new Receipt(price, price - total, total);
    }
}
