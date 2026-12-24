package study.time;

import study.FeePolicy;
import study.charge.Rental;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

// #region fee
/** 대여 한 건의 지금 요금. "지금"은 밖에서 받은 시계에게 물어요. */
public class UsageFee {
    private final Clock clock;

    public UsageFee(Clock clock) { this.clock = clock; }

    public long overSeconds(Rental rental) {
        Instant now = clock.instant();
        Instant returned = rental.returnedAt();
        Instant end = returned != null && returned.isBefore(now) ? returned : now;   // 둘 중 이른 쪽
        return Math.max(0, Duration.between(rental.freeUntil(), end).toSeconds());
    }

    public long won(Rental rental) { return FeePolicy.price(overSeconds(rental)); }
}
// #endregion
