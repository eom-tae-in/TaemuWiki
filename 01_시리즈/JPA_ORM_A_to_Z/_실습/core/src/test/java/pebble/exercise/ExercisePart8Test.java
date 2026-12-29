package pebble.exercise;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import pebble.LabTest;
import pebble.lab.LabData;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import pebble.station.StationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/** 연습문제 29와 31의 답을 직접 실행해 확인해요. */
@Import(ExercisePart8Test.ReadOnlyRename.class)
class ExercisePart8Test extends LabTest {

    // #region ex29
    record Card(String rentalId, String stationName, Instant startedUtc, Integer feeKrw, Long paidKrw) {}

    private List<Card> recentCards() {
        return em.createQuery("""
                select r.id.rentalId, s.nameKo, r.startedUtc, r.feeKrw,
                       (select coalesce(sum(p.amountKrw), 0) from PaymentAttempt p where p.rental = r and p.payState = CAPTURED)
                from Rental r join r.station s
                where r.id.tenantId = 'A'
                order by r.startedUtc desc, r.id.rentalId desc""", Card.class).setMaxResults(4).getResultList();
    }
    // #endregion

    @Test @DisplayName("29: 응답에 필요한 것만 조회하면 SELECT 한 번이다")
    void oneSelect() {
        Observation log = Observation.start("ex-29");
        List<Card> cards = tx.execute(s -> recentCards());
        cards.forEach(c -> log.line("%s", c));
        log.line("SELECT %d번", SqlTrace.count("select")).save();
        assertThat(SqlTrace.count("select")).isEqualTo(1);
        assertThat(cards).extracting(Card::rentalId).containsExactly("R07", "R05", "R06", "R04");
        assertThat(cards).extracting(Card::paidKrw).containsExactly(0L, 0L, 0L, 200L);
    }

    // #region ex31
    static class ReadOnlyRename {                                      // 틀림: 쓰기 메서드에 readOnly를 붙였어요
        private final StationRepository stations;
        ReadOnlyRename(StationRepository stations) { this.stations = stations; }
        @Transactional(readOnly = true)
        public void rename(String name) { stations.findById(new StationId("A", "S1")).orElseThrow().rename(name); }
    }
    // #endregion

    @Autowired ReadOnlyRename readOnly;

    @Test @DisplayName("31: readOnly로 틀린 구현은 커밋까지 가는 시험만 잡는다")
    void readOnlyRename() {
        Observation log = Observation.start("ex-31");
        String inTest = tx.execute(status -> {
            status.setRollbackOnly();
            readOnly.rename("중앙역");
            em.flush();
            em.clear();
            return em.find(Station.class, new StationId("A", "S1")).getNameKo();
        });
        log.line("테스트의 트랜잭션 안(flush·clear까지): %s", inTest);
        LabData.reset(jdbc);
        readOnly.rename("중앙역");
        log.line("테스트가 트랜잭션을 열지 않았을 때:   %s", committedName("A", "S1")).save();
        assertThat(inTest).isEqualTo("중앙역");
        assertThat(committedName("A", "S1")).isEqualTo("가람역");
    }
}
