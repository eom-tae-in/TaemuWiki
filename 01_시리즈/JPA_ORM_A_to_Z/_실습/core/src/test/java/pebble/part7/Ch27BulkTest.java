package pebble.part7;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import pebble.LabTest;
import pebble.bike.Bike;
import pebble.bike.BikeId;
import pebble.bike.BikeRepository;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import pebble.station.Station;
import pebble.station.StationId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.dao.OptimisticLockingFailureException;

/** 27장. 벌크 UPDATE 이후 왜 화면에 옛 값이 나올까? */
class Ch27BulkTest extends LabTest {

    static final RentalId R03 = new RentalId("A", "R03");

    @Autowired BikeRepository bikes;
    private BulkRentals bulk;

    @BeforeEach void repository() { bulk = new JpaRepositoryFactory(em).getRepository(BulkRentals.class); }   // 비교용이라 직접 만들어요

    private String committedRental(String id) {
        return SqlTrace.verify(() -> tx.execute(s -> jdbc.queryForObject("select concat(rider_id, ' ', station_id, ' ', fee_krw) from rental where tenant_id = 'A' and rental_id = ?", String.class, id)));
    }

    @Test @DisplayName("벌크 UPDATE는 DB만 바꾸고, 읽어 둔 객체는 옛 값으로 남는다")
    void stale() {
        Observation log = Observation.start("27-stale");
        tx.executeWithoutResult(status -> {
            // #region stale
            Rental rental = em.find(Rental.class, R03);   // 요금 1,000원
            int changed = bulk.discountPlain();   // 전부 100원 할인
            int again = em.find(Rental.class, R03).getFeeKrw();   // 다시 찾아도
            int queried = em.createQuery("select r from Rental r where r.id = :id",
                    Rental.class)
                    // JPQL로 다시 조회해도
                    .setParameter("id", R03).getSingleResult().getFeeKrw();
            int column = em.createQuery("select r.feeKrw from Rental r "
                    + "where r.id = :id", Integer.class)
                    .setParameter("id", R03).getSingleResult();   // 값만 조회하면
            // #endregion
            log.line("바뀐 행 %d", changed).line("find %d원, JPQL 엔티티 조회 %d원, JPQL 값 조회 %d원", again, queried, column);
            em.refresh(rental);
            log.line("refresh 뒤 %d원", rental.getFeeKrw());
            assertThat(again).isEqualTo(1000);
            assertThat(column).isEqualTo(900);
        });
        log.sql().save();
    }

    @Test @DisplayName("오래된 객체를 고치면 벌크로 바꾼 값까지 되돌린다")
    void staleWrite() {
        Observation log = Observation.start("27-stale-write");
        tx.executeWithoutResult(status -> {
            // #region stale-write
            Rental rental = em.find(Rental.class, R03);   // 요금 1,000원을 들고 있어요
            Station park = em.find(Station.class, new StationId("A", "S4"));
            bulk.discountPlain();                                            // DB는 900원
            rental.departFrom(park);   // 대여소만 바꿨어요
            // #endregion
        });
        log.line("커밋된 값 %s", committedRental("R03")).sql().save();
        assertThat(committedRental("R03")).isEqualTo("U2 S4 1000");
    }

    @Test @DisplayName("clear만 하면 아직 안 나간 다른 수정이 사라진다")
    void lostPending() {
        Observation log = Observation.start("27-pending");
        for (boolean flush : new boolean[] {false, true}) {
            SqlTrace.clear();
            tx.executeWithoutResult(status -> {
                // #region pending
                // 아직 UPDATE가 안 나갔어요
                em.find(Station.class, new StationId("A", "S1")).rename("중앙역");
                if (flush) bulk.flushDiscountClear(); else bulk.discountThenClear();
                // #endregion
            });
            log.line(flush ? "flushAutomatically + clearAutomatically" : "clearAutomatically만").line("  대여소 이름 %s", committedName("A", "S1"));
            SqlTrace.events().stream().filter(e -> e.kind.equals("update")).forEach(e -> log.line("  %s", e.sql.replaceAll(" where .*", " where …")));
        }
        log.save();
    }

    @Test @DisplayName("같은 표를 바꾸는 벌크 앞에서는 Hibernate가 먼저 flush한다")
    void autoFlush() {
        Observation log = Observation.start("27-auto-flush");
        tx.executeWithoutResult(status -> {
            // #region auto-flush
            // 바뀐 엔티티가 rental 표예요
            em.find(Rental.class, new RentalId("A", "R06")).close(800);
            bulk.discountThenClear();   // 벌크 대상도 rental 표예요
            // #endregion
        });
        log.line("R06 %s", committedRental("R06"));
        SqlTrace.events().stream().filter(e -> e.kind.equals("update")).forEach(e -> log.line("  %s", e.sql.replaceAll(" where .*", " where …")));
        log.save();
        assertThat(committedRental("R06")).endsWith("700");
    }

    @Test @DisplayName("버전을 올리지 않은 벌크는 다른 사람의 낙관적 잠금을 속인다")
    void version() {
        Observation log = Observation.start("27-version");
        for (String set : List.of("update Bike b set b.bikeState = AVAILABLE where b.id.tenantId = 'A'",
                "update versioned Bike b set b.bikeState = AVAILABLE where b.id.tenantId = 'A'")) {
            SqlTrace.verify(() -> jdbc.update("update bike set bike_state = 'AVAILABLE', version_no = 7"));
            String result;
            try {
                tx.executeWithoutResult(status -> {
                    Bike mine = bikes.findById(new BikeId("A", "B17")).orElseThrow();       // 버전 7을 읽었어요
                    java.util.concurrent.CompletableFuture.runAsync(() -> tx.executeWithoutResult(s -> em.createQuery(set).executeUpdate())).join();
                    mine.hold();
                });
                result = "통과(중간의 벌크 변경을 눈치채지 못함)";
            } catch (OptimisticLockingFailureException e) { result = e.getClass().getSimpleName(); }
            String sql = SqlTrace.events().stream().filter(e -> e.sql != null && e.sql.contains("update bike") && !e.sql.contains("bike_id=?")).map(e -> e.sql).findFirst().orElse("");
            log.line("%s", set).line("  SQL  %s", sql).line("  결과 %s", result);
            SqlTrace.clear();
        }
        log.save();
    }
}
