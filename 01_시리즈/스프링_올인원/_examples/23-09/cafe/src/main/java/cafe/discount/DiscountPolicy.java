package cafe.discount;

import cafe.member.Member;

public interface DiscountPolicy {
    int discount(Member member, int price);
}
