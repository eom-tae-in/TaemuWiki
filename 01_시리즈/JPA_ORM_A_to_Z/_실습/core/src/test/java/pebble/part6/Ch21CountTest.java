package pebble.part6;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;

import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.payment.PayState;
import pebble.rental.Rental;
import pebble.rental.RideState;
import pebble.station.Station;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 21장. 대여가 네 건이면 항상 쿼리 다섯 번일까? (실습 C1~C4) */
class Ch21CountTest extends LabTest {

    static final Instant FROM = Instant.parse("2026-05-17T15:00:00Z");       // 한국 시각 5월 18일 0시
    static final Instant UNTIL = Instant.parse("2026-05-18T15:00:00Z");      // 5월 19일 0시

    // #region list
    static final String LIST = """
            select r
            from Rental r
            where r.id.tenantId = :tenant
              and r.rideState = :closed
              and r.startedUtc >= :fromUtc
              and r.startedUtc < :untilUtc
            order by r.startedUtc desc, r.id.rentalId desc""";
    // #endregion

    private List<Rental> list() {
        return em.createQuery(LIST, Rental.class).setParameter("tenant", "A").setParameter("closed", RideState.CLOSED)
                .setParameter("fromUtc", FROM).setParameter("untilUtc", UNTIL).getResultList();
    }

    // #region reads
    static void basics(List<Rental> rentals)   { rentals.forEach(Rental::getFeeKrw); }
    static void stations(List<Rental> rentals) {
        rentals.forEach(r -> r.getStation().getNameKo());
    }
    static void attempts(List<Rental> rentals) {
        rentals.forEach(r -> r.getAttempts().forEach(p -> p.getAmountKrw()));
    }
    // #endregion

    @Test @DisplayName("C1~C4: 추가 쿼리는 읽은 연관의 종류마다 따로 는다")
    void hypotheses() {
        Observation log = Observation.start("21-c1-c4");
        assertThat(measure(log, "C1 기본 속성만       ", Ch21CountTest::basics).total()).isEqualTo(1);
        assertThat(measure(log, "C2 대여소 이름       ", Ch21CountTest::stations).total()).isEqualTo(3);
        assertThat(measure(log, "C3 결제 시도         ", Ch21CountTest::attempts).total()).isEqualTo(5);
        assertThat(measure(log, "C4 대여소와 결제 시도", rentals -> { stations(rentals); attempts(rentals); }).total()).isEqualTo(7);
        log.save();
    }

    private Tally measure(Observation log, String name, Consumer<List<Rental>> read) {
        return tx.execute(status -> {                              // 새 트랜잭션이라 영속성 컨텍스트도 새것이에요
            SqlTrace.clear();
            List<Rental> rentals = list();
            read.accept(rentals);
            Tally tally = Tally.now();
            log.line("%s  %s", name, tally);
            return tally;
        });
    }

    @Test @DisplayName("C4의 SQL 일곱 개와 화면에 보일 값")
    void seven() {
        Observation log = Observation.start("21-seven");
        tx.executeWithoutResult(status -> {
            SqlTrace.clear();
            // #region c4
            List<Rental> rentals = list();
            for (Rental r : rentals) {
                int captured = r.getAttempts().stream().filter(p -> p.getPayState() == PayState.CAPTURED)
                        .mapToInt(p -> p.getAmountKrw()).sum();
                log.line("%s %s 시도 %d건 성공 %,d원", r.getId().getRentalId(), r.getStation().getNameKo(), r.getAttempts().size(), captured);
            }
            // #endregion
            assertThat(rentals).extracting(r -> r.getId().getRentalId()).containsExactly("R05", "R04", "R03", "R02");
            assertThat(rentals).extracting(r -> r.getAttempts().size()).containsExactly(0, 1, 1, 3);
        });
        log.line("").sql().save();
    }

    @Test @DisplayName("대여는 네 건 그대로, 가리키는 대여소의 수만 바꾼다")
    void distinctTargets() {
        Observation log = Observation.start("21-targets");
        SqlTrace.verify(() -> jdbc.update("""
                insert into rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
                values ('A', 'R08', 'S4', 'U5', '2026-05-18 07:00:00', 'OPEN', null)"""));
        for (List<String> ids : List.of(List.of("R01", "R02", "R03", "R07"), List.of("R02", "R03", "R04", "R05"), List.of("R01", "R04", "R06", "R08"))) {
            tx.executeWithoutResult(status -> {
                SqlTrace.clear();
                List<Rental> rentals = em.createQuery("select r from Rental r where r.id.tenantId = 'A' and r.id.rentalId in :ids", Rental.class)
                        .setParameter("ids", ids).getResultList();
                stations(rentals);
                long places = rentals.stream().map(Rental::getStationId).distinct().count();
                Tally tally = Tally.now();
                log.line("대여 %d건, 대여소 %d곳: %s", rentals.size(), places, tally);
                assertThat(tally.station()).isEqualTo(places);
            });
        }
        log.save();
    }

    @Test @DisplayName("한 번에 하나씩만 바꾼다: 1차 캐시, 배치 크기, 서브셀렉트")
    void controls() {
        Observation log = Observation.start("21-controls");
        both(log, "기준(하나씩)                 ", session -> {});
        both(log, "대여소를 먼저 읽어 둠        ", session -> session.createSelectionQuery("select s from Station s where s.id.tenantId = 'A'", Station.class).getResultList());
        both(log, "같은 컨텍스트에서 두 번째로  ", session -> { List<Rental> first = list(); stations(first); attempts(first); });
        both(log, "배치 크기 2                  ", session -> session.setFetchBatchSize(2));
        both(log, "배치 크기 10                 ", session -> session.setFetchBatchSize(10));
        both(log, "서브셀렉트                   ", session -> session.setSubselectFetchingEnabled(true));
        log.save();
    }

    private void both(Observation log, String name, Consumer<Session> prepare) {
        tx.executeWithoutResult(status -> {
            // #region both
            prepare.accept(em.unwrap(Session.class));     // 조건 하나만 바꿔요
            SqlTrace.clear();   // 준비하면서 나간 SQL은 세지 않아요
            List<Rental> rentals = list();
            stations(rentals);
            attempts(rentals);
            log.line("%s %s", name, Tally.now());
            // #endregion
        });
    }

    @Test @DisplayName("Hibernate 통계와 JDBC 기록장이 센 값이 같은지 맞춰 본다")
    void statistics() {
        Observation log = Observation.start("21-statistics");
        var statistics = emf.unwrap(SessionFactory.class).getStatistics();
        tx.executeWithoutResult(status -> {
            statistics.clear();
            SqlTrace.clear();
            List<Rental> rentals = list();
            stations(rentals);
            attempts(rentals);
            log.line("JDBC 기록장   %s", Tally.now());
            log.line("준비한 문장   %d", statistics.getPrepareStatementCount());
            log.line("쿼리 실행     %d  (JPQL을 실행한 횟수만 세요)", statistics.getQueryExecutionCount());
            log.line("엔티티 추가 조회 %d, 컬렉션 추가 조회 %d", statistics.getEntityFetchCount(), statistics.getCollectionFetchCount());
            log.line("읽은 엔티티   %d", statistics.getEntityLoadCount());
        });
        log.save();
    }
}
