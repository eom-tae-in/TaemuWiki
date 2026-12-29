package pebble.rental.search;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import pebble.payment.PayState;
import pebble.payment.PaymentAttempt;
import pebble.payment.PaymentAttempt_;
import pebble.rental.Rental;
import pebble.rental.RentalId_;
import pebble.rental.Rental_;
import pebble.station.Station_;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 표준 Criteria API로 만든 검색이에요. */
@Repository
class CriteriaRentalSearch implements RentalSearch {

    private final EntityManager em;

    CriteriaRentalSearch(EntityManager em) { this.em = em; }

    // #region criteria
    @Override
    @Transactional(readOnly = true)
    public List<RentalRow> search(String tenantId, RentalFilter filter, RentalSort sort,
            int limit) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<RentalRow> query = cb.createQuery(RentalRow.class);
        Root<Rental> r = query.from(Rental.class);
        var station = r.join(Rental_.station);

        // #region criteria-where
        List<Predicate> where = new ArrayList<>();
        // 항상
        where.add(cb.equal(r.get(Rental_.id).get(RentalId_.tenantId),
                Objects.requireNonNull(tenantId)));
        if (filter.stationId() != null)
            where.add(cb.equal(r.get(Rental_.stationId), filter.stationId()));
        if (filter.riderId() != null)
            where.add(cb.equal(r.get(Rental_.riderId), filter.riderId()));
        // #endregion
        if (filter.rideState() != null)
            where.add(cb.equal(r.get(Rental_.rideState), filter.rideState()));
        if (filter.startedIn() != null) {
            where.add(cb.greaterThanOrEqualTo(r.get(Rental_.startedUtc),
                    filter.startedIn().from()));
            where.add(cb.lessThan(r.get(Rental_.startedUtc), filter.startedIn().until()));
        }
        if (filter.unpaidOnly())
            where.add(cb.gt(r.get(Rental_.feeKrw), captured(cb, query, r)));

        query.select(cb.construct(RentalRow.class,
                r.get(Rental_.id).get(RentalId_.rentalId),
                        station.get(Station_.nameKo), r.get(Rental_.riderId),
                        r.get(Rental_.startedUtc),
                        r.get(Rental_.rideState), r.get(Rental_.feeKrw)))
                .where(where.toArray(Predicate[]::new))
                .orderBy(orders(cb, r, sort));
        return em.createQuery(query).setMaxResults(limit).getResultList();
    }
    // #endregion

    // #region criteria-subquery
    /** 이 대여의 성공 결제 합계. 결제가 없으면 0이에요. */
    private static jakarta.persistence.criteria.Expression<Long> captured(CriteriaBuilder cb, CriteriaQuery<?> query, Root<Rental> r) {
        Subquery<Long> sum = query.subquery(Long.class);
        Root<PaymentAttempt> p = sum.from(PaymentAttempt.class);
        sum.select(cb.sumAsLong(p.get(PaymentAttempt_.amountKrw)))
                .where(cb.equal(p.get(PaymentAttempt_.rental), r),
                        cb.equal(p.get(PaymentAttempt_.payState), PayState.CAPTURED));
        return cb.coalesce(sum, 0L);
    }
    // #endregion

    private static List<Order> orders(CriteriaBuilder cb, Root<Rental> r, RentalSort sort) {
        var id = r.get(Rental_.id).get(RentalId_.rentalId);
        return switch (sort) {
            case NEWEST -> List.of(cb.desc(r.get(Rental_.startedUtc)), cb.desc(id));
            case HIGHEST_FEE -> List.of(cb.desc(r.get(Rental_.feeKrw)), cb.desc(id));
        };
    }
}
