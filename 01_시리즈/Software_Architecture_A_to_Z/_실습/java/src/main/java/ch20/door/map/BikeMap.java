package ch20.door.map;

import ch20.door.rental.Rentals;

public record BikeMap(Rentals rentals) {
    public boolean free(String id) { return rentals.find(id).at() != null; }
}
