package ride.rewards.application;

import java.util.Optional;
import ride.rental.RentalReturned;
import ride.rewards.ConflictingFact;
import ride.rewards.domain.ReturnPolicy.Quote;

public interface RewardBook {
    record Fact(String rentalId, String rider, String bike, long atMs) {
        static Fact from(RentalReturned e) {
            return new Fact(e.rentalId(), e.rider(), e.bike(), e.returnedAt().toEpochMilli());
        }
        void requireSame(Fact incoming) {
            if (!equals(incoming)) throw new ConflictingFact("같은 지급인데 내용이 달라요");
        }
    }

    Optional<Fact> seen(String tenant, String eventId);
    Optional<Fact> paid(String tenant, String rentalId);
    void remember(RentalReturned e);
    void grant(RentalReturned e, Quote quote);
}
