package pebble.rental;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RentalRepository
        extends JpaRepository<Rental, RentalId>, JpaSpecificationExecutor<Rental>, RentalBilling {

    // #region derived
    List<Rental> findByIdTenantIdAndStationIdAndRideState(String tenantId,
            String stationId, RideState rideState);

    long countByIdTenantIdAndStationId(String tenantId, String stationId);

    boolean existsByIdTenantIdAndRiderIdAndRideState(String tenantId, String riderId,
            RideState rideState);

    List<Rental> findTop2ByIdTenantIdOrderByStartedUtcDescIdRentalIdDesc(String tenantId);

    // 연관을 건너가요
    List<Rental> findByIdTenantIdAndStationNameKo(String tenantId, String stationName);
    // #endregion

    // #region query
    @Query("""
            select r from Rental r
            where r.id.tenantId = :tenantId
              and r.rideState = CLOSED
              and r.startedUtc >= :from and r.startedUtc < :until
            """)
    List<Rental> findClosedIn(@Param("tenantId") String tenantId,
            @Param("from") Instant from,
                              @Param("until") Instant until, Sort sort);
    // #endregion
}
