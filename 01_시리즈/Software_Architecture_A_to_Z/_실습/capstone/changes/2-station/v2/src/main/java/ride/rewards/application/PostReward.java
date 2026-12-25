package ride.rewards.application;

import ride.rental.RentalReturned;
import ride.rewards.Credits;
import ride.rewards.MyRewards.Unpaid;
import ride.rewards.domain.ReturnPolicy;
import ride.rewards.domain.ReturnPolicy.*;

public record PostReward(RewardBook book, ReturnPolicy policy) implements Credits {
    //#region post
    @Override public Result post(RentalReturned e) {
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
        return switch (policy.decide(
                e.tenant(), e.returnedAt(), e.station())) {
            case Pay p -> { book.grant(e, p); yield Result.POSTED; }
            case NotEligible n -> note(e, Unpaid.NOT_ELIGIBLE, n);
            case NeedsStation n -> note(e, Unpaid.NEEDS_STATION, n);
        };
    }
    //#endregion
    private Result note(RentalReturned e, Unpaid why, Decision d) { book.note(e, why, d.version()); return Result.NOT_PAID; }
}
