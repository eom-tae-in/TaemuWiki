package ride.rental;

import java.time.Instant;
import java.util.Objects;

public record RentalReturned(String tenant, String eventId, String rentalId,
                             String rider, String bike, Instant returnedAt) {
    public RentalReturned {
        for (var id : new String[]{tenant, eventId, rentalId, rider, bike}) {
            if (id == null || !id.matches("[A-Za-z0-9_-]{1,32}"))
                throw new IllegalArgumentException("invalid id");
        }
        Objects.requireNonNull(returnedAt);
        if (!returnedAt.equals(Instant.ofEpochMilli(returnedAt.toEpochMilli())))
            throw new IllegalArgumentException("millisecond precision required");
    }
}
