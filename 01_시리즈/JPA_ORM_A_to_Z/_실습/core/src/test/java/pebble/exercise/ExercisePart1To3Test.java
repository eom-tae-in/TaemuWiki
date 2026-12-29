package pebble.exercise;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.payment.PayState;
import pebble.payment.PaymentAttempt;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import pebble.station.Station;
import pebble.station.StationId;
import pebble.station.StationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 연습문제 00, 02, 04, 06, 07, 10, 11의 답을 직접 실행해 확인해요. */
class ExercisePart1To3Test extends LabTest {

    static final StationId S1 = new StationId("A", "S1");
    static final StationId S2 = new StationId("A", "S2");

    @Autowired StationRepository stations;

    @Test @DisplayName("00: flush를 지우면 UPDATE가 없고, 끝난 뒤의 이름은 똑같다")
    void withoutFlush() {
        Observation log = Observation.start("ex-00");
        // #region ex00
        tx.executeWithoutResult(status -> {
            em.find(Station.class, S1).rename("가람역 2번 출구");
            // em.flush()를 지웠어요
            String inside = SqlTrace.verify(() -> jdbc.queryForObject(
                    "select name_ko from station "
                            + "where tenant_id = 'A' and station_id = 'S1'", String.class));
            log.line("같은 트랜잭션에서 읽은 이름 = %s, UPDATE %d번", inside,
                    SqlTrace.count("update"));
            status.setRollbackOnly();
        });
        // #endregion
        log.line("끝난 뒤의 이름 = %s, UPDATE %d번", committedName("A", "S1"), SqlTrace.count("update")).save();
        assertThat(SqlTrace.count("update")).isZero();
        assertThat(committedName("A", "S1")).isEqualTo("가람역");
    }

    @Test @DisplayName("02: 트랜잭션으로 감싸면 연결도 커밋도 한 번, 객체도 하나다")
    void oneTransaction() {
        Observation log = Observation.start("ex-02");
        // #region ex02
        tx.executeWithoutResult(status -> {
            Station first = stations.findById(S1).orElseThrow();
            Station second = stations.findById(S1).orElseThrow();
            log.line("first == second  %s", first == second);
        });
        // #endregion
        long selects = SqlTrace.count("select"), commits = SqlTrace.count("commit");
        log.sql(true).save();
        assertThat(selects).isEqualTo(1);
        assertThat(commits).isEqualTo(1);
    }

    @Test @DisplayName("04: 사이에 clear하면 다른 객체가 되고 SELECT가 두 번이다")
    void clearBetweenFinds() {
        Observation log = Observation.start("ex-04");
        // #region ex04
        tx.executeWithoutResult(status -> {
            Station first = em.find(Station.class, S1);
            em.clear();
            Station second = em.find(Station.class, S1);
            log.line("== %s, 키가 같은가 %s, SELECT %d번", first == second,
                    first.getId().equals(second.getId()), SqlTrace.count("select"));
        });
        // #endregion
        log.save();
        assertThat(SqlTrace.count("select")).isEqualTo(2);
    }

    @Test @DisplayName("06: 쿼리가 대여소 표를 읽을 때만 먼저 flush한다")
    void flushDependsOnTables() {
        Observation log = Observation.start("ex-06");
        // #region ex06
        for (String jpql : List.of("select count(r) from Rental r",
                "select count(r) from Rental r where r.station.nameKo = '가람역'")) {
            tx.executeWithoutResult(status -> {
                em.find(Station.class, S1).rename("새 이름");
                SqlTrace.clear();
                Long count = em.createQuery(jpql, Long.class).getSingleResult();
                log.line("%s", jpql).line("  조회 전에 UPDATE %d번, 결과 %d건",
                        SqlTrace.count("update"), count);
                status.setRollbackOnly();
            });
        }
        // #endregion
        log.save();
    }

    @Test @DisplayName("07: detach한 변경과 refresh한 변경은 나가지 않는다")
    void detachAndRefresh() {
        Observation log = Observation.start("ex-07");
        // #region ex07
        tx.executeWithoutResult(status -> {
            Station one = em.find(Station.class, S1), two = em.find(Station.class, S2);
            one.rename("하나"); two.rename("둘");
            em.detach(one);                 // S1은 이제 지켜보지 않아요
        });
        log.line("detach:  UPDATE %d번, S1 %s, S2 %s", SqlTrace.count("update"),
                committedName("A", "S1"), committedName("A", "S2"));
        SqlTrace.clear();
        tx.executeWithoutResult(status -> {
            Station one = em.find(Station.class, S1), two = em.find(Station.class, S2);
            one.rename("셋"); two.rename("넷");
            em.refresh(one);                // S1은 DB의 값으로 돌아가요
        });
        log.line("refresh: UPDATE %d번, S1 %s, S2 %s", SqlTrace.count("update"),
                committedName("A", "S1"), committedName("A", "S2"));
        // #endregion
        log.save();
        assertThat(committedName("A", "S1")).isEqualTo("가람역");
        assertThat(committedName("A", "S2")).isEqualTo("넷");
    }

    @Test @DisplayName("10: 대여 번호 문자열로만 묶으면 두 지역의 R02가 합쳐진다")
    void groupingKey() {
        Observation log = Observation.start("ex-10");
        tx.executeWithoutResult(status -> {
            // #region ex10
            List<PaymentAttempt> captured = em.createQuery(
                    "select p from PaymentAttempt p where p.payState = :state",
                    PaymentAttempt.class).setParameter("state", PayState.CAPTURED)
                    .getResultList();
            Map<String, Integer> byText = captured.stream().collect(Collectors.groupingBy(
                    p -> p.getRental().getId().getRentalId(), TreeMap::new,
                    Collectors.summingInt(PaymentAttempt::getAmountKrw)));
            Map<RentalId, Integer> byKey = captured.stream().collect(Collectors.groupingBy(
                    p -> p.getRental().getId(),
                    Collectors.summingInt(PaymentAttempt::getAmountKrw)));
            // #endregion
            log.line("번호 문자열로: R02 = %,d원", byText.get("R02"));
            log.line("RentalId로:    A/R02 = %,d원, B/R02 = %,d원", byKey.get(new RentalId("A", "R02")), byKey.get(new RentalId("B", "R02")));
            assertThat(byText.get("R02")).isEqualTo(9_000);
            assertThat(byKey.get(new RentalId("A", "R02"))).isEqualTo(1_000);
        });
        log.save();
    }

    @Test @DisplayName("11: between은 끝을 포함해서 7월 1일 0시의 대여를 두 달에 센다")
    void between() {
        Observation log = Observation.start("ex-11");
        ZoneId kst = ZoneId.of("Asia/Seoul");
        Instant june = YearMonth.of(2026, 6).atDay(1).atStartOfDay(kst).toInstant();
        Instant july = YearMonth.of(2026, 7).atDay(1).atStartOfDay(kst).toInstant();
        Instant august = YearMonth.of(2026, 8).atDay(1).atStartOfDay(kst).toInstant();
        tx.executeWithoutResult(status -> {
            Station s1 = em.find(Station.class, S1);
            em.persist(Rental.open(new RentalId("A", "T-3"), s1, "u8", july.minusSeconds(1)));
            em.persist(Rental.open(new RentalId("A", "T-4"), s1, "u8", july));                 // 한국의 7월 1일 0시
        });
        // #region ex11
        String closed = "select r.id.rentalId from Rental r where r.riderId = 'u8' "
                + "and r.startedUtc between :from and :until order by r.startedUtc";
        String halfOpen = "select r.id.rentalId from Rental r where r.riderId = 'u8' "
                + "and r.startedUtc >= :from and r.startedUtc < :until order by r.startedUtc";
        // #endregion
        for (String jpql : List.of(closed, halfOpen)) {
            List<String> inJune = found(jpql, june, july), inJuly = found(jpql, july, august);
            log.line("%s 6월 %s, 7월 %s, 더하면 %d건", jpql.equals(closed) ? "between:   " : ">= 와 <:   ", inJune, inJuly, inJune.size() + inJuly.size());
        }
        log.save();
        assertThat(found(closed, june, july)).containsExactly("T-3", "T-4");
        assertThat(found(halfOpen, june, july)).containsExactly("T-3");
    }

    private List<String> found(String jpql, Instant from, Instant until) {
        return tx.execute(s -> em.createQuery(jpql, String.class).setParameter("from", from).setParameter("until", until).getResultList());
    }
}
