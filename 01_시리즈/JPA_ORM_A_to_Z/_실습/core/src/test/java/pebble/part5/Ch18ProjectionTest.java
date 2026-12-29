package pebble.part5;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import org.hibernate.engine.spi.SessionImplementor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.data.repository.Repository;

/** 18장. 응답에 세 필드만 필요한데 엔티티를 모두 읽어야 할까? */
class Ch18ProjectionTest extends LabTest {

    // #region dto
    // #region dto-one
    // 요금이 없으면 null
    public record FeeRow(String rentalId, String stationName, Integer feeKrw) {}
    // #endregion
    // null을 담지 못해요
    public record StrictFeeRow(String rentalId, String stationName, int feeKrw) {}
    // #endregion

    // #region interfaces
    public interface FeeView {   // 닫힌 프로젝션: 필요한 열이 정해져 있어요
        String getRiderId();
        Integer getFeeKrw();
    }

    // #region nested
    public interface FeeWithStation {                  // 중첩 프로젝션
        Integer getFeeKrw();
        StationName getStation();
        interface StationName { String getNameKo(); }
    // #endregion
    }

    interface Rentals extends Repository<Rental, RentalId> {
        List<FeeView> findByIdTenantIdAndStationId(String tenantId, String stationId);

        List<FeeWithStation> findByIdTenantIdAndRiderId(String tenantId, String riderId);

        // #region record-row
        @Query("select r.id.rentalId, s.nameKo, r.feeKrw from Rental r join r.station s "
                + "where r.id.tenantId = ?1 order by r.id.rentalId")
        List<FeeRow> rows(String tenantId);
        // #endregion
    }
    // #endregion

    @Test @DisplayName("같은 세 값을 여섯 가지로 읽는다")
    void sixWays() {
        Observation log = Observation.start("18-ways");
        // #region ways
        measure(log, "엔티티", em -> em.createQuery(
                "select r from Rental r join fetch r.station where r.id.tenantId = 'A' "
                        + "order by r.id.rentalId", Rental.class).getResultList());
        measure(log, "Object[]", em -> em.createQuery(
                "select r.id.rentalId, s.nameKo, r.feeKrw from Rental r join r.station s "
                        + "where r.id.tenantId = 'A' order by r.id.rentalId",
                        Object[].class).getResultList());
        measure(log, "Tuple", em -> em.createQuery(
                "select r.id.rentalId as id, s.nameKo as name, r.feeKrw as fee "
                        + "from Rental r join r.station s where r.id.tenantId = 'A' "
                                + "order by r.id.rentalId", Tuple.class).getResultList());
        // #region ways-new
        measure(log, "생성자 표현식", em -> em.createQuery("""
                select new pebble.part5.Ch18ProjectionTest$FeeRow(r.id.rentalId, s.nameKo, r.feeKrw)
                from Rental r join r.station s where r.id.tenantId = 'A'
                order by r.id.rentalId""", FeeRow.class).getResultList());
        // #endregion
        measure(log, "record로 받기(Spring Data)", em -> repo(em).rows("A"));
        measure(log, "네이티브 SQL", em -> em.createNativeQuery("""
                select r.rental_id, s.name_ko, r.fee_krw from rental r
                join station s on s.tenant_id = r.tenant_id
                and s.station_id = r.station_id
                where r.tenant_id = 'A' order by r.rental_id""",
                        Object[].class).getResultList());
        // #endregion
        log.save();
    }

    private static Rentals repo(EntityManager em) { return new JpaRepositoryFactory(em).getRepository(Rentals.class); }

    interface Read { List<?> run(EntityManager em); }

    private void measure(Observation log, String name, Read read) {
        tx.executeWithoutResult(status -> {
            SqlTrace.clear();
            List<?> rows = read.run(em);
            int managed = em.unwrap(SessionImplementor.class).getPersistenceContext().getNumberOfManagedEntities();
            String sql = SqlTrace.events().stream().filter(e -> e.kind.equals("select")).findFirst().orElseThrow().sql;
            int columns = sql.substring(0, sql.toLowerCase().indexOf(" from ")).split(",").length;
            Object first = rows.getFirst();
            log.line("%s: 행 %d, 열 %d, 관리되는 엔티티 %d, 첫 행 %s", name, rows.size(), columns, managed,
                    first instanceof Rental r ? "Rental(" + r.getId() + ")" : first instanceof Object[] a ? Arrays.toString(a)
                            : first instanceof Tuple t ? "Tuple" + Arrays.toString(t.toArray()) : first.toString());
        });
    }

    @Test @DisplayName("인터페이스 프로젝션: 중첩하면 연관 엔티티 전체를 읽는다")
    void interfaces() {
        Observation log = Observation.start("18-interface");
        tx.executeWithoutResult(status -> {
            SqlTrace.clear();
            FeeView flat = repo(em).findByIdTenantIdAndStationId("A", "S2").getFirst();
            log.line("닫힌 프로젝션: %s / %s", flat.getRiderId(), flat.getFeeKrw()).sql();
            SqlTrace.clear();
            FeeWithStation nested = repo(em).findByIdTenantIdAndRiderId("A", "U2").getFirst();
            log.line("").line("중첩 프로젝션: %s / %s", nested.getStation().getNameKo(), nested.getFeeKrw()).sql();
            log.line("관리되는 엔티티 %d개", em.unwrap(SessionImplementor.class).getPersistenceContext().getNumberOfManagedEntities());
        });
        log.save();
    }

    @Test @DisplayName("매핑이 실패하는 시점: 생성자가 없을 때와 NULL이 들어올 때")
    void failures() {
        Observation log = Observation.start("18-failures");
        fail(log, "인자 순서가 다른 생성자", """
                select new pebble.part5.Ch18ProjectionTest$FeeRow(r.feeKrw, r.id.rentalId, s.nameKo)
                from Rental r join r.station s""");
        fail(log, "NULL 요금을 int로      ", """
                select new pebble.part5.Ch18ProjectionTest$StrictFeeRow(r.id.rentalId, s.nameKo, r.feeKrw)
                from Rental r join r.station s where r.id.tenantId = 'A' order by r.id.rentalId""");
        log.save();
    }

    private void fail(Observation log, String name, String jpql) {
        tx.executeWithoutResult(status -> {
            jakarta.persistence.TypedQuery<Object> query;
            try { query = em.createQuery(jpql, Object.class); }
            catch (RuntimeException e) { log.line("%s: 쿼리를 만들 때 실패 (%s)", name, root(e)); status.setRollbackOnly(); return; }
            try { log.line("%s: 결과 %d건", name, query.getResultList().size()); }
            catch (RuntimeException e) { log.line("%s: 실행하다 실패 (%s)", name, root(e)); status.setRollbackOnly(); }
        });
    }

    private static String root(Throwable e) {
        Throwable t = NestedExceptionUtils.getMostSpecificCause(e);
        return t.getClass().getSimpleName() + ": " + String.valueOf(t.getMessage()).lines().findFirst().orElse("").replaceAll("pebble[.\\w]*[$]", "");
    }

    @Test @DisplayName("합계의 타입은 JPQL과 네이티브 SQL이 다르고, 합칠 것이 없으면 NULL이다")
    void sums() {
        Observation log = Observation.start("18-sum");
        tx.executeWithoutResult(status -> {
            // #region billed
            List<Tuple> billed = em.createQuery("""
                    select s.id.stationId as station, sum(r.feeKrw) as billed, coalesce(sum(r.feeKrw), 0) as safe
                    from Station s
                    left join Rental r on r.station = s and r.rideState = CLOSED
                         and r.startedUtc >= :from and r.startedUtc < :until
                    where s.id.tenantId = 'A'
                    group by s.id.stationId order by s.id.stationId""", Tuple.class)
                    .setParameter("from", Ch17DerivedTest.FROM)
                    .setParameter("until", Ch17DerivedTest.UNTIL).getResultList();
            // #endregion
            billed.forEach(t -> log.line("%s: 청구액 %s, coalesce %s", t.get("station"), t.get("billed"), t.get("safe")));
            log.line("JPQL sum의 타입:    %s", billed.getFirst().get("billed").getClass().getSimpleName());
            Object nativeSum = em.createNativeQuery("select sum(fee_krw) from rental where tenant_id = 'A'").getSingleResult();
            log.line("네이티브 sum의 타입: %s", nativeSum.getClass().getSimpleName());
            assertThat(billed.getFirst().get("billed", Long.class)).isEqualTo(2000L);
            assertThat(billed.stream().mapToLong(t -> t.get("safe", Long.class)).sum()).isEqualTo(2500L);
        });
        log.save();
    }
}
