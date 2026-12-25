package ride.rental;

import java.time.Instant;
import java.util.Objects;

/** 반납 사실. station이 null이면 "없음"이 아니라 "모름"이에요. */
public record RentalReturned(String tenant, String eventId, String rentalId,
                             String rider, String bike, Instant returnedAt, String station) {
    public RentalReturned {
        for (var id : new String[]{tenant, eventId, rentalId, rider, bike}) {
            if (id == null || !id.matches("[A-Za-z0-9_-]{1,32}"))
                throw new IllegalArgumentException("invalid id");
        }
        if (station != null && !station.matches("[A-Za-z0-9_-]{1,32}")) throw new IllegalArgumentException("invalid station");
        Objects.requireNonNull(returnedAt);
        if (!returnedAt.equals(Instant.ofEpochMilli(returnedAt.toEpochMilli())))
            throw new IllegalArgumentException("millisecond precision required");
    }
}
