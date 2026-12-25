package ride.rental;

import java.time.Instant;

public interface ReturnBike {
    RentalReturned close(String tenant, String rentalId, String eventId, Instant at);
}
