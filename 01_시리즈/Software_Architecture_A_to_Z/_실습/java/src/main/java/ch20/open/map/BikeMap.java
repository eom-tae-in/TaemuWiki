package ch20.open.map;

import ch20.open.rental.RentalTable;

public record BikeMap(RentalTable rentals) {
    public boolean free(String id) { return rentals.find(id).returnedAt() != null; }
}
