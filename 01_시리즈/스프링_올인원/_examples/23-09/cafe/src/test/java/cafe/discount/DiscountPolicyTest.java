package cafe.discount;

import static org.assertj.core.api.Assertions.assertThat;

import cafe.member.Grade;
import cafe.member.Member;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DiscountPolicyTest {

    @ParameterizedTest(name = "{0} {1}원 → 정액 {2}원, 정률 {3}원")
    @CsvSource({
        "VIP,   4500, 1000, 450",
        "BASIC, 4500, 0,    0",
        "VIP,   4555, 1000, 455",      // 1원 아래는 버려요
        "VIP,   500,  500,  50",       // 가격보다 많이 깎을 수 없어요
    })
    void 등급과_가격에_따라_깎는다(Grade grade, int price, int fixed, int rate) {
        Member member = new Member("손님", grade);

        assertThat(new FixedDiscountPolicy().discount(member, price)).isEqualTo(fixed);
        assertThat(new RateDiscountPolicy(10).discount(member, price)).isEqualTo(rate);
    }
}
