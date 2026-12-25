package ride.rental.domain;

import java.time.Instant;
import java.util.Objects;

public record Rental(String tenant, String id, String rider, String bike,
                     String eventId, Instant returnedAt) {
    public Rental {
        if ((eventId == null) != (returnedAt == null))
            throw new IllegalArgumentException("incomplete return");
    }

    public boolean closed() { return returnedAt != null; }

    public Rental close(String candidateId, Instant at) {
        Objects.requireNonNull(candidateId);
        Objects.requireNonNull(at);
        if (!closed()) return new Rental(tenant, id, rider, bike, candidateId, at);
        if (!returnedAt.equals(at))
            throw new IllegalStateException("conflicting return time");
        return this;
    }
}
