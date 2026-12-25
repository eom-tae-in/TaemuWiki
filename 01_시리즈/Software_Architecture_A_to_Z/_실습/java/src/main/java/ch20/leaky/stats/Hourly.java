package ch20.leaky.stats;

import ch20.leaky.rental.Rentals;

public record Hourly(Rentals rentals) {
    public long hour(String id) { return rentals.find(id).returnedAt().getEpochSecond() / 3600; }
}
