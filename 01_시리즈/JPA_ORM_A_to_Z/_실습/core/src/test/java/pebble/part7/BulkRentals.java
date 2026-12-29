package pebble.part7;

import pebble.rental.Rental;
import pebble.rental.RentalId;
import pebble.rental.RideState;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 27장에서 옵션만 다른 벌크 UPDATE 네 개를 비교하려고 만든 저장소예요. */
interface BulkRentals extends Repository<Rental, RentalId> {

    String DISCOUNT = "update Rental r set r.feeKrw = r.feeKrw - 100 where r.id.tenantId = 'A' and r.rideState = CLOSED and r.feeKrw >= 100";

    // #region modifying
    @Modifying @Query(DISCOUNT)
    int discountPlain();

    @Modifying(clearAutomatically = true) @Query(DISCOUNT)
    int discountThenClear();

    @Modifying(flushAutomatically = true, clearAutomatically = true) @Query(DISCOUNT)
    int flushDiscountClear();
    // #endregion

    @Modifying @Query("update Rental r set r.riderId = :to where r.id.tenantId = 'A' and r.riderId = :from")
    int moveRider(@Param("from") String from, @Param("to") String to);

    long countByRideState(RideState state);
}
