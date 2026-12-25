package ride.rental.application;

import java.time.Instant;
import ride.rental.RentalReturned;
import ride.rental.ReturnBike;

public record CloseRental(ReturnStore store) implements ReturnBike {
    @Override
    public RentalReturned close(String tenant, String rentalId, String eventId, Instant at) {
        var before = store.lock(tenant, rentalId);
        var after = before.close(eventId, at);
        var fact = new RentalReturned(after.tenant(), after.eventId(), after.id(),
                                      after.rider(), after.bike(), after.returnedAt());
        if (!before.closed()) {
            store.save(after);
            store.enqueue(fact);
        }
        return fact;
    }
}
