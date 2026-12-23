package cafe.discount;

import cafe.member.Grade;
import cafe.member.Member;

public class RateDiscountPolicy implements DiscountPolicy {
    private final int percent;

    public RateDiscountPolicy(int percent) {
        this.percent = percent;
    }

    @Override
    public int discount(Member member, int price) {
        return member.grade() == Grade.VIP ? price * percent / 100 : 0;
    }
}
