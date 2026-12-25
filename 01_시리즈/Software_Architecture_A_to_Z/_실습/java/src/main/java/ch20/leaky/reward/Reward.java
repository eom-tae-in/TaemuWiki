package ch20.leaky.reward;

import ch20.leaky.rental.Rentals;

public record Reward(Rentals rentals) {
    public int points(String id) { return rentals.find(id).returnedAt().isBefore(CUT) ? 200 : 300; }
    private static final java.time.Instant CUT = java.time.Instant.parse("2026-03-31T15:00:00Z");
}
