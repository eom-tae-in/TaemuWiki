package pebble.stats;

import jakarta.persistence.EntityManager;
import java.util.List;
import pebble.rental.RentalId;
import org.springframework.stereotype.Component;

/** DTO 조합에 쓰는 조회 셋이에요. 셋 다 한 줄이 무엇인지 분명해요. */
@Component
public class StatsQueries {

    public record StationName(String stationId, String name) {}
    public record ClosedRental(RentalId id, String stationId, String riderId, int feeKrw) {}
    public record Paid(RentalId rentalId, long amountKrw) {}

    private final EntityManager em;

    public StatsQueries(EntityManager em) { this.em = em; }

    // #region queries
    /** 한 줄 = 대여소 한 곳. 실적이 없어도 나와요. */
    public List<StationName> stations(String tenantId) {
        return em.createQuery("""
                select new pebble.stats.StatsQueries$StationName(
                           s.id.stationId, s.nameKo)
                from Station s where s.id.tenantId = :tenantId
                order by s.id.stationId""", StationName.class)
                .setParameter("tenantId", tenantId)
                .getResultList();
    }

    /** 한 줄 = 반납한 대여 한 건. 요금은 여기에서 한 번만 나와요. */
    public List<ClosedRental> closedRentals(String tenantId, Period period) {
        return em.createQuery("""
                select new pebble.stats.StatsQueries$ClosedRental(
                           r.id, r.stationId, r.riderId, r.feeKrw)
                from Rental r
                where r.id.tenantId = :tenantId and r.rideState = CLOSED
                  and r.startedUtc >= :from and r.startedUtc < :until
                order by r.id.rentalId""", ClosedRental.class)
                .setParameter("tenantId", tenantId)
                .setParameter("from", period.from())
                .setParameter("until", period.until())
                .getResultList();
    }

    // #region paid
    /** 한 줄 = 성공한 결제가 있는 대여 한 건. 여러 번 냈어도 DB가 먼저 더해요. */
    public List<Paid> paidByRental(String tenantId, Period period) {
        return em.createQuery("""
                select new pebble.stats.StatsQueries$Paid(
                           r.id, sum(p.amountKrw))
                from PaymentAttempt p join p.rental r
                where r.id.tenantId = :tenantId and r.rideState = CLOSED
                  and r.startedUtc >= :from and r.startedUtc < :until
                  and p.payState = CAPTURED
                group by r.id""", Paid.class)
                .setParameter("tenantId", tenantId)
                .setParameter("from", period.from())
                .setParameter("until", period.until())
                .getResultList();
    }
    // #endregion
    // #endregion
}
