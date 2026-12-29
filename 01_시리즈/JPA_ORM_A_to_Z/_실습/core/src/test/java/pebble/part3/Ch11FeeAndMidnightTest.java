package pebble.part3;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import pebble.LabTest;
import pebble.lab.Observation;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import pebble.station.Station;
import pebble.station.StationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 11장 완료 과제. 무료 반납과 미정 요금, 자정 경계를 저장하고 다시 읽어요. */
class Ch11FeeAndMidnightTest extends LabTest {

    static final ZoneId KST = ZoneId.of("Asia/Seoul");

    @Test @DisplayName("무료 반납 0원과 아직 모르는 요금 NULL은 다시 읽어도 다르다")
    void freeAndUnknown() {
        Observation log = Observation.start("11-fee");
        // #region fee
        tx.executeWithoutResult(status -> {
            Station s1 = em.find(Station.class, new StationId("A", "S1"));
            Rental free = Rental.open(new RentalId("A", "X-free"), s1, "u9",
                    Instant.parse("2026-06-01T00:00:00Z"));
            free.close(0);                                     // 무료로 반납했어요
            em.persist(free);
            em.persist(Rental.open(new RentalId("A", "X-open"), s1, "u9",
                    Instant.parse("2026-06-01T00:00:00Z")));
        });
        tx.executeWithoutResult(status -> {
            for (String id : List.of("X-free", "X-open")) {
                Rental r = em.find(Rental.class, new RentalId("A", id));
                log.line("%s: 상태 %s, 요금 %s", id, r.getRideState(), r.getFeeKrw());
            }
            log.line("요금 합계(sum): %s, 요금 평균(avg): %s, 요금이 있는 건수(count): %s",
                    em.createQuery("select sum(r.feeKrw) from Rental r "
                            + "where r.riderId = 'u9'", Long.class).getSingleResult(),
                    em.createQuery("select avg(r.feeKrw) from Rental r "
                            + "where r.riderId = 'u9'", Double.class).getSingleResult(),
                    em.createQuery("select count(r.feeKrw) from Rental r "
                            + "where r.riderId = 'u9'", Long.class).getSingleResult());
        });
        // #endregion
        log.save();
    }

    @Test @DisplayName("한국의 6월은 UTC 5월 31일 15시에 시작한다")
    void monthBoundary() {
        Observation log = Observation.start("11-month");
        // #region month
        YearMonth june = YearMonth.of(2026, 6);
        Instant from = june.atDay(1).atStartOfDay(KST).toInstant();               // 포함
        // 포함하지 않음
        Instant until = june.plusMonths(1).atDay(1).atStartOfDay(KST).toInstant();
        // #endregion
        log.line("한국의 2026년 6월: %s 이상, %s 미만", from, until);
        tx.executeWithoutResult(status -> {
            Station s1 = em.find(Station.class, new StationId("A", "S1"));
            em.persist(Rental.open(new RentalId("A", "T-1"), s1, "u8", from.minusSeconds(1)));
            em.persist(Rental.open(new RentalId("A", "T-2"), s1, "u8", from));
            em.persist(Rental.open(new RentalId("A", "T-3"), s1, "u8", until.minusSeconds(1)));
            em.persist(Rental.open(new RentalId("A", "T-4"), s1, "u8", until));
        });
        List<Rental> found = tx.execute(status -> em.createQuery("""
                select r from Rental r
                where r.riderId = 'u8' and r.startedUtc >= :from and r.startedUtc < :until
                order by r.startedUtc""", Rental.class).setParameter("from", from).setParameter("until", until).getResultList());
        for (Rental r : found) {
            LocalDate day = r.getStartedUtc().atZone(KST).toLocalDate();
            log.line("6월에 든 대여 %s: UTC %s, 한국 날짜 %s", r.getId().getRentalId(), r.getStartedUtc(), day);
        }
        log.save();
        assertThat(found).extracting(r -> r.getId().getRentalId()).containsExactly("T-2", "T-3");
    }
}
