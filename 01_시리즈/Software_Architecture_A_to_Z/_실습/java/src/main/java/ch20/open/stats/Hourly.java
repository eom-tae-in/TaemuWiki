package ch20.open.stats;

import ch20.open.rental.RentalTable;

public record Hourly(RentalTable rentals) {
    public long hour(String id) { return rentals.find(id).returnedAt().getEpochSecond() / 3600; }
}
