package pebble.rental;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import pebble.station.StationId;

// #region fragment-impl
/** 이름 끝의 Impl을 보고 Spring Data가 찾아서 저장소에 끼워 넣어요. */
class RentalBillingImpl implements RentalBilling {

    private final EntityManager em;

    RentalBillingImpl(EntityManager em) { this.em = em; }

    @Override
    public Map<StationId, Long> billedByStation(String tenantId, Instant from,
            Instant until) {
        Map<StationId, Long> billed = new LinkedHashMap<>();
        em.createQuery("""
                        select r.stationId as stationId, sum(r.feeKrw) as billed
                        from Rental r
                        where r.id.tenantId = :tenantId and r.rideState = CLOSED
                          and r.startedUtc >= :from and r.startedUtc < :until
                        group by r.stationId order by r.stationId""", Tuple.class)
                .setParameter("tenantId", tenantId).setParameter("from", from)
                .setParameter("until", until)
                .getResultList()
                .forEach(t ->
                        billed.put(new StationId(tenantId,
                                t.get("stationId", String.class)),
                                t.get("billed", Long.class)));
        return billed;
    }
}
// #endregion
