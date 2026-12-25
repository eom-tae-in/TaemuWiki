package ride.rental;

import java.util.Optional;

public interface PendingReturns {
    Optional<RentalReturned> find(String tenant, String eventId);
    void acknowledge(String tenant, String eventId);
}
