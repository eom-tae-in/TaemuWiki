package ride.rewards.domain;

import java.time.Instant;

public final class ReturnPolicy {
    private static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    public record Quote(String version, int points) { }

    public Quote quote(Instant returnedAt) {
        return returnedAt.isBefore(CUT) ? new Quote("v1", 200) : new Quote("v2", 350);
    }
}
