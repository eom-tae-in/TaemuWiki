package pebble.measure;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import pebble.payment.PayState;
import pebble.payment.PaymentAttempt;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import org.hibernate.Session;

/** 같은 화면을 만드는 네 가지 방법이에요. A/S1에서 2월 첫 주에 반납까지 끝난 대여를 최신순으로 보여 줘요. */
final class Ways {

    interface Way { List<RentalItem> page(EntityManager em, Cursor cursor, int size); }

    static final Instant FROM = Instant.parse("2026-02-01T00:00:00Z");
    static final Instant UNTIL = Instant.parse("2026-02-08T00:00:00Z");

    static final Map<String, Way> ALL = new LinkedHashMap<>();
    static {
        ALL.put("지연 로딩", Ways::lazy);
        ALL.put("배치 로딩 100", Ways::batch);
        ALL.put("번호 먼저", Ways::idsFirst);
        ALL.put("전용 DTO", Ways::dto);
    }

    private Ways() {}

    // #region condition
    private static final String WHERE = """
            where r.id.tenantId = 'A' and r.stationId = 'S1'
              and r.rideState = CLOSED
              and r.startedUtc >= :from and r.startedUtc < :until""";
    private static final String NEXT = """
            and (r.startedUtc < :at
                 or (r.startedUtc = :at and r.id.rentalId < :id))""";
    private static final String ORDER =
            " order by r.startedUtc desc, r.id.rentalId desc";
    // #endregion

    private static <T> TypedQuery<T> query(EntityManager em, String select, Class<T> type, Cursor cursor, int size) {
        TypedQuery<T> q = em.createQuery(select + " " + WHERE + (cursor == null ? "" : " " + NEXT) + ORDER, type)
                .setParameter("from", FROM).setParameter("until", UNTIL).setMaxResults(size);
        return cursor == null ? q : q.setParameter("at", cursor.startedUtc()).setParameter("id", cursor.rentalId());
    }

    private static RentalItem item(Rental r) {
        long paid = r.getAttempts().stream().filter(p -> p.getPayState() == PayState.CAPTURED)
                .mapToLong(PaymentAttempt::getAmountKrw).sum();
        return new RentalItem(r.getId().getRentalId(), r.getStartedUtc(), r.getStation().getNameKo(), r.getFeeKrw(), paid);
    }

    // #region ways
    static List<RentalItem> lazy(EntityManager em, Cursor cursor, int size) {
        return query(em, "select r from Rental r", Rental.class, cursor, size)
                .getResultStream().map(Ways::item).toList();  // 한 건마다 결제를 읽어요
    }

    static List<RentalItem> batch(EntityManager em, Cursor cursor, int size) {
        em.unwrap(Session.class).setFetchBatchSize(100);      // 결제를 모아 읽어요
        return query(em, "select r from Rental r join fetch r.station",
                Rental.class, cursor, size)
                .getResultList().stream().map(Ways::item).toList();
    }

    static List<RentalItem> idsFirst(EntityManager em, Cursor cursor, int size) {
        List<RentalId> ids = query(em, "select r.id from Rental r",
                RentalId.class, cursor, size).getResultList();
        if (ids.isEmpty()) return List.of();
        Map<RentalId, Rental> found = em.createQuery("""
                select r from Rental r join fetch r.station
                left join fetch r.attempts where r.id in :ids""", Rental.class)
                .setParameter("ids", ids).getResultStream()
                .collect(Collectors.toMap(Rental::getId, Function.identity()));
        return ids.stream().map(found::get)      // 번호의 순서대로 다시 놓아요
                .map(Ways::item).toList();
    }

    // #region dto
    static List<RentalItem> dto(EntityManager em, Cursor cursor, int size) {
        return query(em, DTO, RentalItem.class, cursor, size).getResultList();
    }

    private static final String DTO = """
                select new pebble.measure.RentalItem(
                    r.id.rentalId, r.startedUtc, s.nameKo, r.feeKrw,
                    coalesce((select sum(p.amountKrw) from PaymentAttempt p
                              where p.rental = r and p.payState = CAPTURED), 0L))
                from Rental r join r.station s""";
    // #endregion
    // #endregion

    /** 비교용: 앞의 행을 세어서 건너뛰어요. */
    static List<RentalItem> dtoOffset(EntityManager em, int skip, int size) {
        return query(em, DTO, RentalItem.class, null, size).setFirstResult(skip).getResultList();
    }
}
