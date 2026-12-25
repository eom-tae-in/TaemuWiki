package ch20.leaky.map;

import ch20.leaky.rental.Rentals;

public record BikeMap(Rentals rentals) {
    public boolean free(String id) { return rentals.find(id).returnedAt() != null; }
}
