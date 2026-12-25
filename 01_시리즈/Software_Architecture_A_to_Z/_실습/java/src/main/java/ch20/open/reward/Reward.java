package ch20.open.reward;

import ch20.open.rental.RentalTable;

public record Reward(RentalTable rentals) {
    public int points(String id) { return rentals.find(id).returnedAt().isBefore(CUT) ? 200 : 300; }
    private static final java.time.Instant CUT = java.time.Instant.parse("2026-03-31T15:00:00Z");
}
