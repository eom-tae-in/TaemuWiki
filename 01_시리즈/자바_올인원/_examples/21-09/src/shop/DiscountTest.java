package shop;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

// 처음 쓴 테스트: 모든 줄을 지나감
public class DiscountTest {
    @Test public void 할인_없음() { assertEquals(1_000, Discount.apply(1_000, 1, false)); }
    @Test public void 대량_구매_10퍼센트() { assertEquals(18_000, Discount.apply(1_000, 20, false)); }
    @Test public void 회원_5000원_추가_할인() { assertEquals(55_000, Discount.apply(10_000, 6, true)); }
}
