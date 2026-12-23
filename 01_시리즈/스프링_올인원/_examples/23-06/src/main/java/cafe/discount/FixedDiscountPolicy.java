package cafe.discount;

import cafe.member.Grade;
import cafe.member.Member;

public class FixedDiscountPolicy implements DiscountPolicy {
    @Override
    public int discount(Member member, int price) {
        return member.grade() == Grade.VIP ? Math.min(1_000, price) : 0;
    }
}
