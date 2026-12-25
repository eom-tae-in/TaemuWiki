package ride.rewards.application;

import java.util.Optional;
import ride.rental.RentalReturned;
import ride.rewards.ConflictingFact;
import ride.rewards.MyRewards.Unpaid;
import ride.rewards.domain.ReturnPolicy.Pay;

public interface RewardBook {
    record Fact(String rentalId, String rider, String bike, long atMs, String station) {
        static Fact from(RentalReturned e) {
            return new Fact(e.rentalId(), e.rider(), e.bike(), e.returnedAt().toEpochMilli(), e.station());
        }
        void requireSame(Fact incoming) {
            // 모르던 대여소를 알게 된 것은 충돌이 아니에요
            var known = station == null || incoming.station == null ? new Fact(rentalId, rider, bike, atMs, incoming.station) : this;
            if (!known.equals(incoming)) throw new ConflictingFact("같은 지급인데 내용이 달라요");
        }
    }

    Optional<Fact> seen(String tenant, String eventId);
    Optional<Fact> paid(String tenant, String rentalId);
    void remember(RentalReturned e);
    void grant(RentalReturned e, Pay pay);
    /** 주지 않은 까닭. 같은 대여의 까닭은 새 것으로 바꿔요. */
    void note(RentalReturned e, Unpaid why, String policy);
}
