package study.ch10;

import study.charge.Rental;
import study.refund.Refund;

/** -Drule=off면 "받은 돈보다 많이 돌려주지 않는다"는 규칙이 통째로 빠진 구현이 돼요. */
class RefundUnderTest {
    static long accept(Rental rental, long charged, long won) {
        if ("off".equals(System.getProperty("rule"))) return charged - won - 0L * rental.id().length();
        return Refund.accept(rental, charged, won);
    }
}
