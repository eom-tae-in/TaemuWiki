package bike.ride;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 대여 하나의 원장을 지금 시각에 맞춰요. 몇 번 불러도 결과가 같아요. */
@Service @Profile("ride")
public class FeeDesk {
    protected final RideBook book;
    protected final FeeRule rule;
    protected final FeeLedger ledger;
    public FeeDesk(RideBook book, FeeRule rule, FeeLedger ledger) { this.book = book; this.rule = rule; this.ledger = ledger; }

    // #region settle
    @Transactional
    public void settle(String tenant, String rideId, long now) {
        Ride ride = book.lock(tenant, rideId).orElseThrow();
        int due = rule.blocks(ride.startedAt(), ride.returnedAt(), now);
        for (int block = 1; block <= due; block++)      // 지난번에 빠진 구간도 채워요
            ledger.charge(ride, block);
        if (ride.returnedAt() != null) ledger.giveBackAfter(ride, due);
    }
    // #endregion
}
