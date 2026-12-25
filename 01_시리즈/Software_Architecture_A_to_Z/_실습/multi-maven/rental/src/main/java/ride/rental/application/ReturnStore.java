package ride.rental.application;

import ride.rental.RentalReturned;
import ride.rental.domain.Rental;

public interface ReturnStore {
    Rental lock(String tenant, String rentalId);
    void save(Rental closed);
    void enqueue(RentalReturned event);
}
