package pebble.rental.search;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;
import pebble.rental.Rental;
import pebble.rental.search.RentalFilter.Period;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 대여 목록을 나눠 읽는 방법들이에요(23장). */
@Repository
public class RentalPages {

    // #region cursor
    /** 다음 페이지를 어디서부터 읽을지예요. 시각이 같을 수 있어서 번호를 함께 들고 다녀요. */
    public record Cursor(Instant startedUtc, String rentalId) {
        static Cursor of(Rental last) {
            return new Cursor(last.getStartedUtc(), last.getId().getRentalId());
        }
    }

    // next가 null이면 마지막이에요
    public record Slab(List<Rental> rentals, Cursor next) {}
    // #endregion

    private final EntityManager em;

    public RentalPages(EntityManager em) { this.em = em; }

    // #region keyset
    /** 커서 뒤의 대여를 size개 읽어요. 하나 더 읽어 보고 다음이 있는지 알아내요. */
    @Transactional(readOnly = true)
    public Slab closedAfter(String tenantId, Period period, Cursor cursor, int size) {
        // #region cursor-after
        String after = cursor == null ? "" : """
                  and (r.startedUtc < :startedUtc
                       or (r.startedUtc = :startedUtc and r.id.rentalId < :rentalId))
                """;
        // #endregion
        var query = em.createQuery("""
                select r from Rental r
                where r.id.tenantId = :tenantId and r.rideState = CLOSED
                  and r.startedUtc >= :from and r.startedUtc < :until
                """ + after + "order by r.startedUtc desc, r.id.rentalId desc",
                        Rental.class)
                .setParameter("tenantId", tenantId).setParameter("from", period.from())
                .setParameter("until", period.until())
                .setMaxResults(size + 1);
        if (cursor != null)
            query.setParameter("startedUtc", cursor.startedUtc())
            .setParameter("rentalId", cursor.rentalId());

        // #region keyset-next
        List<Rental> found = query.getResultList();
        List<Rental> page = found.size() > size ? found.subList(0, size) : found;
        return new Slab(page, found.size() > size ? Cursor.of(page.getLast()) : null);
        // #endregion
    }
    // #endregion

    // #region ids-first
    /** 번호만 먼저 나누고, 그 번호의 대여와 연관을 한 번에 읽어요. */
    @Transactional(readOnly = true)
    public List<Rental> closedWithAttempts(String tenantId, Period period, int offset,
            int size) {
        List<String> ids = em.createQuery("""
                select r.id.rentalId from Rental r
                where r.id.tenantId = :tenantId and r.rideState = CLOSED
                  and r.startedUtc >= :from and r.startedUtc < :until
                order by r.startedUtc desc, r.id.rentalId desc""", String.class)
                .setParameter("tenantId", tenantId).setParameter("from", period.from())
                .setParameter("until", period.until())
                .setFirstResult(offset).setMaxResults(size).getResultList();
        if (ids.isEmpty()) return List.of();   // 빈 in 목록을 보내지 않아요

        // #region ids-detail
        List<Rental> rentals = em.createQuery("""
                select r from Rental r join fetch r.station left join fetch r.attempts
                where r.id.tenantId = :tenantId and r.id.rentalId in :ids""",
                        Rental.class)    // 지역은 여기에도 필요해요
                .setParameter("tenantId", tenantId).setParameter("ids", ids)
                .getResultList();
        // #endregion
        Map<String, Integer> order = new HashMap<>();
        for (String id : ids) order.put(id, order.size());
        // 순서 되돌리기
        return rentals.stream()
                .sorted(Comparator.comparing(r -> order.get(r.getId().getRentalId())))
                .toList();
    }
    // #endregion
}
