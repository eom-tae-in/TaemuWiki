package shop;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

// 뮤테이션 테스트가 알려 준 빈틈을 메운 테스트: 경계값
public class DiscountBoundaryTest {
    @Test public void 딱_10개면_할인() { assertEquals(9_000, Discount.apply(1_000, 10, false)); }
    @Test public void 아홉_개면_할인_없음() { assertEquals(9_000, Discount.apply(1_000, 9, false)); }
    @Test public void 회원_딱_5만원이면_추가_할인_없음() { assertEquals(50_000, Discount.apply(10_000, 5, true)); }
    @Test public void 비회원_5만원_초과는_추가_할인_없음() { assertEquals(60_000, Discount.apply(10_000, 6, false)); }
}
