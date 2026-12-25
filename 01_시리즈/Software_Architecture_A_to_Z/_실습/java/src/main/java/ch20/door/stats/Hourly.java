package ch20.door.stats;

import ch20.door.rental.Rentals;

public record Hourly(Rentals rentals) {
    public long hour(String id) { return rentals.find(id).at().getEpochSecond() / 3600; }
}
