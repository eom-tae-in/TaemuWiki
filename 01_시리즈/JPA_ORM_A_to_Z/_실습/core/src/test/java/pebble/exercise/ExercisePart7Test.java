package pebble.exercise;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** 연습문제 24~27의 답을 직접 실행해 확인해요. */
class ExercisePart7Test extends LabTest {

    static final StationId S1 = new StationId("A", "S1");

    @Autowired BikeRepository bikes;

    private String committedRental(String id) {
        return SqlTrace.verify(() -> tx.execute(s -> jdbc.queryForObject("select concat(station_id, ' ', fee_krw) from rental where tenant_id = 'A' and rental_id = ?", String.class, id)));
    }

    @Test @DisplayName("24: 예외 직전에 flush해도 롤백된다")
    void flushBeforeException() {
        Observation log = Observation.start("ex-24");
        try {
            // #region ex24
            tx.executeWithoutResult(status -> {
                em.find(Station.class, S1).rename("중앙역");
                em.flush();                                             // UPDATE는 이미 나갔어요
                throw new IllegalStateException("업무 규칙 위반");
            });
            // #endregion
        } catch (IllegalStateException e) { log.line("DB의 이름 %s", committedName("A", "S1")); }
        log.sql().save();
        assertThat(committedName("A", "S1")).isEqualTo("가람역");
    }

    @Test @DisplayName("25: 바깥이 잠근 행을 REQUIRES_NEW가 고치면 자기 자신을 기다린다")
    void selfLock() {
        Observation log = Observation.start("ex-25");
        TransactionTemplate fresh = new TransactionTemplate(tx.getTransactionManager());
        fresh.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        long start = System.nanoTime();
        try {
            // #region ex25
            tx.executeWithoutResult(outer -> {
                em.find(Station.class, S1).rename("바깥");
                em.flush();                                             // S1 행을 잠갔어요. 풀리는 것은 바깥이 끝날 때예요
                fresh.executeWithoutResult(inner -> em.find(Station.class, S1).rename("안쪽"));
            });
            // #endregion
        } catch (RuntimeException e) {
            log.line("약 %d초 뒤 %s", Math.round((System.nanoTime() - start) / 1e9), e.getClass().getSimpleName());
        }
        log.line("DB의 이름 %s", committedName("A", "S1")).save();
        assertThat(committedName("A", "S1")).isEqualTo("가람역");
    }

    @Test @DisplayName("26: flush하기 전에는 객체의 버전이 올라가지 않는다")
    void versionBeforeFlush() {
        Observation log = Observation.start("ex-26");
        tx.executeWithoutResult(status -> {
            // #region ex26
            Bike bike = bikes.findById(new BikeId("A", "B17")).orElseThrow();
            bike.hold();
            int before = bike.getVersionNo();
            bikes.flush();
            int after = bike.getVersionNo();
            // #endregion
            log.line("flush 전 %d, flush 뒤 %d", before, after);
            assertThat(before).isEqualTo(7);
            assertThat(after).isEqualTo(8);
        });
        log.save();
    }

    @Test @DisplayName("27: clear한 뒤에 옛 변수를 고치면 조용히 사라진다")
    void detachedAfterClear() {
        Observation log = Observation.start("ex-27");
        tx.executeWithoutResult(status -> {
            // #region ex27
            Rental rental = em.find(Rental.class, new RentalId("A", "R03"));
            Station park = em.find(Station.class, new StationId("A", "S4"));
            em.flush();
            em.createQuery("update Rental r set r.feeKrw = r.feeKrw - 100 where r.id.tenantId = 'A' and r.rideState = CLOSED and r.feeKrw >= 100").executeUpdate();
            em.clear();
            rental.departFrom(park);                                    // 준영속 객체예요
            // #endregion
            log.line("관리 중인가 %s", em.contains(rental));
        });
        log.line("커밋된 값 %s", committedRental("R03")).save();
        assertThat(committedRental("R03")).isEqualTo("S1 900");
    }
}
