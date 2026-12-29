package pebble.rental.search;

import java.util.Objects;

import pebble.rental.Rental;
import pebble.rental.RentalId_;
import pebble.rental.Rental_;
import pebble.rental.RideState;
import org.springframework.data.jpa.domain.Specification;

// #region specs
/** 조건 하나를 이름 있는 조각 하나로 만들어 두고 이어 붙여요. */
public final class RentalSpecs {

    private RentalSpecs() {}

    // #region specs-two
    public static Specification<Rental> inTenant(String tenantId) {
        Objects.requireNonNull(tenantId, "지역은 필수예요");
        return (r, query, cb) ->
                cb.equal(r.get(Rental_.id).get(RentalId_.tenantId), tenantId);
    }

    public static Specification<Rental> riddenBy(String riderId) {
        return (r, query, cb) -> cb.equal(r.get(Rental_.riderId), riderId);
    // #endregion
    }

    public static Specification<Rental> inState(RideState state) {
        return (r, query, cb) -> cb.equal(r.get(Rental_.rideState), state);
    }

    public static Specification<Rental> startedIn(RentalFilter.Period period) {
        return (r, query, cb) ->
                cb.and(cb.greaterThanOrEqualTo(r.get(Rental_.startedUtc), period.from()),
                cb.lessThan(r.get(Rental_.startedUtc), period.until()));
    }
}
// #endregion
