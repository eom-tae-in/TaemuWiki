package ride.rewards.application;

import ride.rental.RentalReturned;
import ride.rewards.Credits;
import ride.rewards.domain.ReturnPolicy;

public record PostReward(RewardBook book, ReturnPolicy policy) implements Credits {
    @Override
    public Result post(RentalReturned e) {
        var incoming = RewardBook.Fact.from(e);
        var seen = book.seen(e.tenant(), e.eventId());
        if (seen.isPresent()) {
            seen.get().requireSame(incoming);
            return Result.SEEN_EVENT;
        }

        book.remember(e);
        var paid = book.paid(e.tenant(), e.rentalId());
        if (paid.isPresent()) {
            paid.get().requireSame(incoming);
            return Result.ALREADY_PAID;
        }

        book.grant(e, policy.quote(e.returnedAt()));
        return Result.POSTED;
    }
}
