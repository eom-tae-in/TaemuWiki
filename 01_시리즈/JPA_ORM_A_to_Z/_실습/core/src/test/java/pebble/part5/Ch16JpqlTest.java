package pebble.part5;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;

import jakarta.persistence.EntityManager;
import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.payment.PayState;
import pebble.rental.Rental;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 16장. JPQL에는 왜 테이블명 대신 엔티티명이 나올까? */
class Ch16JpqlTest extends LabTest {

    @Test @DisplayName("JPQL은 클래스와 필드의 이름으로 묻는다")
    void entityNames() {
        Observation log = Observation.start("16-translate");
        tx.executeWithoutResult(status -> {
            // #region translate
            List<String> riders = em.createQuery("""
                    select r.riderId from Rental r
                    where r.id.tenantId = :tenantId and r.feeKrw >= :fee
                    order by r.id.rentalId""", String.class)
                    .setParameter("tenantId", "A").setParameter("fee", 1000)
                    .getResultList();
            // #endregion
            log.line("결과: %s", riders).sql();
        });
        tryQuery(log.line(""), "표 이름으로 쓰면", em -> em.createQuery("select r from rental r", Rental.class).getResultList());
        tryQuery(log, "열 이름으로 쓰면", em -> em.createQuery("select r.rider_id from Rental r", String.class).getResultList());
        log.save();
    }

    @Test @DisplayName("0건, 1건, 여러 건일 때 단건 메서드의 동작")
    void singleResult() {
        Observation log = Observation.start("16-single");
        String byRider = "select r from Rental r where r.id.tenantId = 'A' and r.riderId = :rider";
        for (String rider : List.of("U9", "U2", "U1")) {
            int rows = tx.execute(s -> em.createQuery(byRider, Rental.class).setParameter("rider", rider).getResultList().size());
            log.line("%s의 대여 %d건", rider, rows);
            tryQuery(log, "  getSingleResult      ", em -> em.createQuery(byRider, Rental.class).setParameter("rider", rider).getSingleResult().getId());
            tryQuery(log, "  getSingleResultOrNull", em -> {
                Rental r = em.createQuery(byRider, Rental.class).setParameter("rider", rider).getSingleResultOrNull();
                return r == null ? null : r.getId();
            });
        }
        log.save();
    }

    @Test @DisplayName("NULL은 등호로 찾을 수 없고 집계에서 빠진다")
    void nulls() {
        Observation log = Observation.start("16-null");
        tx.executeWithoutResult(status -> {
            // #region null
            Long equalsNull = em.createQuery("select count(r) from Rental r "
                    + "where r.feeKrw = :fee", Long.class)
                    .setParameter("fee", null).getSingleResult();
            Long isNull = em.createQuery("select count(r) from Rental r "
                    + "where r.feeKrw is null", Long.class).getSingleResult();
            Object[] totals = em.createQuery("""
                    select count(r), count(r.feeKrw), sum(r.feeKrw), avg(r.feeKrw)
                    from Rental r where r.id.tenantId = 'A' and r.stationId = :station""",
                            Object[].class)
                    .setParameter("station", "S3").getSingleResult();
            // #endregion
            log.line("fee = null로 찾기: %d건, fee is null로 찾기: %d건", equalsNull, isNull);
            log.line("요금이 전부 NULL인 S3: count(r)=%s, count(fee)=%s, sum=%s, avg=%s", totals);
            log.line("값의 타입: count=%s", totals[0].getClass().getSimpleName());
        });
        log.save();
    }

    @Test @DisplayName("묶고, 묶은 것을 거르고, 서브쿼리로 없는 것을 찾는다")
    void groupAndSubquery() {
        Observation log = Observation.start("16-group");
        tx.executeWithoutResult(status -> {
            // #region group
            List<Object[]> busy = em.createQuery("""
                    select r.stationId, count(r), sum(r.feeKrw)
                    from Rental r
                    where r.id.tenantId = 'A' and r.rideState = CLOSED
                    group by r.stationId
                    having count(r) >= 2
                    order by r.stationId""", Object[].class).getResultList();
            // #endregion
            busy.forEach(row -> log.line("반납 2건 이상: %s", Arrays.toString(row)));
            // #region not-exists
            List<String> neverPaid = em.createQuery("""
                    select r.id.rentalId from Rental r
                    where r.id.tenantId = 'A' and r.rideState = CLOSED
                      and not exists (select 1 from PaymentAttempt p
                                      where p.rental = r and p.payState = :paid)
                    order by r.id.rentalId""",
                            String.class).setParameter("paid", PayState.CAPTURED)
                            .getResultList();
            // #endregion
            log.line("성공한 결제가 없는 반납: %s", neverPaid);
            SqlTrace.clear();
            List<String> noAttempts = em.createQuery("select r.id.rentalId from Rental r where r.id.tenantId = 'A' and r.attempts is empty order by r.id.rentalId", String.class).getResultList();
            log.line("결제 시도 자체가 없는 대여(is empty): %s", noAttempts).sql();
        });
        log.save();
    }

    interface Work { Object run(EntityManager em); }

    private void tryQuery(Observation log, String title, Work work) {
        try {
            log.line("%s: %s", title, tx.<Object>execute(s -> work.run(em)));
        } catch (RuntimeException e) {
            Throwable t = e;
            while (t.getCause() != null) t = t.getCause();
            log.line("%s: %s: %s", title, t.getClass().getSimpleName(), t.getMessage().lines().findFirst().orElse(""));
        }
    }
}
