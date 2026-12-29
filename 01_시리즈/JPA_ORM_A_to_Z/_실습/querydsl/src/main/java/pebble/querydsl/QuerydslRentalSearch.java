package pebble.querydsl;

import static pebble.payment.QPaymentAttempt.paymentAttempt;
import static pebble.rental.QRental.rental;
import static pebble.station.QStation.station;

import java.util.List;
import java.util.Objects;

import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import pebble.payment.PayState;
import pebble.rental.search.RentalFilter;
import pebble.rental.search.RentalRow;
import pebble.rental.search.RentalSearch;
import pebble.rental.search.RentalSort;

public class QuerydslRentalSearch implements RentalSearch {

    private final JPAQueryFactory query;

    public QuerydslRentalSearch(EntityManager em) { this.query = new JPAQueryFactory(em); }

    // #region search
    @Override
    public List<RentalRow> search(String tenantId, RentalFilter filter, RentalSort sort,
            int limit) {
        return query.select(Projections.constructor(RentalRow.class, rental.id.rentalId,
                station.nameKo,
                        rental.riderId, rental.startedUtc, rental.rideState,
                        rental.feeKrw))
                .from(rental).join(rental.station, station)
                // #region search-where
                .where(rental.id.tenantId.eq(Objects.requireNonNull(tenantId)),   // 항상
                        // null은 무시돼요
                        filter.stationId() == null ? null
                                : rental.stationId.eq(filter.stationId()),
                        filter.riderId() == null ? null
                        : rental.riderId.eq(filter.riderId()),
                        filter.rideState() == null ? null
                        : rental.rideState.eq(filter.rideState()),
                        startedIn(filter.startedIn()),
                        filter.unpaidOnly() ? unpaid() : null)
                // #endregion
                .orderBy(orders(sort))
                .limit(limit)
                .fetch();
    }
    // #endregion

    // #region parts
    private static BooleanExpression startedIn(RentalFilter.Period p) {
        return p == null ? null
                : rental.startedUtc.goe(p.from()).and(rental.startedUtc.lt(p.until()));
    }

    private static BooleanExpression unpaid() {
        var captured = JPAExpressions.select(paymentAttempt.amountKrw.sumLong()
                .coalesce(0L)).from(paymentAttempt)
                .where(paymentAttempt.rental.eq(rental),
                        paymentAttempt.payState.eq(PayState.CAPTURED));
        return rental.feeKrw.longValue().gt(captured);
    }
    // #endregion

    private static OrderSpecifier<?>[] orders(RentalSort sort) {
        return switch (sort) {
            case NEWEST -> new OrderSpecifier<?>[] {rental.startedUtc.desc(), rental.id.rentalId.desc()};
            case HIGHEST_FEE -> new OrderSpecifier<?>[] {rental.feeKrw.desc(), rental.id.rentalId.desc()};
        };
    }
}
