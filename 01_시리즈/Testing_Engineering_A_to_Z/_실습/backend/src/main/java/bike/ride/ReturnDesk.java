package bike.ride;

import bike.approval.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** 반납 통지를 받아요. 자전거, 요금, 보낼 보상을 한 트랜잭션에 적어요. */
@Service @Profile("ride")
public class ReturnDesk {
    /** 이미 끝난 대여에 다른 시각의 통지가 왔어요. 사람이 봐야 해요. */
    public static class DifferentTime extends RuntimeException {}
    public static class NoRide extends RuntimeException {}

    private final RideBook book;
    private final BikeRepository bikes;
    private final FeeDesk fees;
    private final RideOutbox outbox;
    private final Clock clock;
    public ReturnDesk(RideBook book, BikeRepository bikes, FeeDesk fees, RideOutbox outbox, Clock clock) { this.book = book; this.bikes = bikes; this.fees = fees; this.outbox = outbox; this.clock = clock; }

    // #region back
    @Transactional
    public void giveBack(String tenant, String rideId, long returnedAt) {
        Ride ride = book.lock(tenant, rideId).orElseThrow(NoRide::new);
        if (ride.returnedAt() != null) {                // 통지가 또 왔어요
            if (ride.returnedAt() != returnedAt) throw new DifferentTime();
            return;
        }
        book.returned(ride, returnedAt);
        var bike = new BikeId(ride.tenantId(), ride.bikeId());
        if (bikes.release(bike, ride.heldVersion()) != 1)
            throw new IllegalStateException("이 대여가 잡은 자전거가 아님");
        fees.settle(ride.tenantId(), rideId, clock.instant().getEpochSecond());
        outbox.reward(ride);
    }
    // #endregion
}
