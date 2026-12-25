package ride.rewards;

import ride.rental.RentalReturned;

public interface Credits {
    enum Result { POSTED, SEEN_EVENT, ALREADY_PAID, NOT_PAID }
    Result post(RentalReturned event);
}
