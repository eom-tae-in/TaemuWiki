package pebble.part2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import pebble.LabTest;
import pebble.lab.Observation;
import pebble.station.Station;
import pebble.station.StationId;
import pebble.station.StationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 05장. save는 INSERT일까, UPDATE일까? 키를 직접 정하는 Station으로 확인한다. */
class Ch05SaveTest extends LabTest {

    @Autowired StationRepository stations;

    @Test @DisplayName("새 대여소를 save하면 SELECT가 먼저 나가고, persist는 INSERT만 나간다")
    void saveAndPersist() {
        Observation log = Observation.start("05-new");
        // #region new
        tx.executeWithoutResult(status -> {
            Station input = new Station(new StationId("A", "S8"), "시장");
            Station saved = stations.save(input);
            log.line("save:    넘긴 객체와 돌려받은 객체가 같은가 %s, 관리 중인 쪽은 %s", input == saved,
                    em.contains(input) ? "넘긴 객체" : "돌려받은 객체");
        });
        log.sql().line("");
        tx.executeWithoutResult(status -> {
            Station input = new Station(new StationId("A", "S9"), "운동장");
            em.persist(input);
            log.line("persist: 관리 중인 쪽은 %s", em.contains(input) ? "넘긴 객체"
                    : "다른 객체");
        });
        log.sql().save();
        // #endregion
    }

    @Test @DisplayName("이미 있는 키로 새 객체를 save하면 조용히 덮어쓰고, persist는 실패한다")
    void duplicateKey() {
        Observation log = Observation.start("05-duplicate");
        // #region duplicate
        tx.executeWithoutResult(status ->
                stations.save(new Station(new StationId("A", "S1"),
                        "실수로 만든 대여소")));
        log.line("save 뒤 A/S1의 이름    = %s", committedName("A", "S1")).sql().line("");

        assertThatThrownBy(() -> tx.executeWithoutResult(status ->
                em.persist(new Station(new StationId("A", "S2"), "실수로 만든 대여소"))))
                .satisfies(e -> log.line("persist는 %s", e.getClass().getSimpleName()));
        log.line("persist 뒤 A/S2의 이름 = %s", committedName("A", "S2")).sql().save();
        // #endregion
        assertThat(committedName("A", "S1")).isEqualTo("실수로 만든 대여소");
        assertThat(committedName("A", "S2")).isEqualTo("도서관");
    }

    @Test @DisplayName("save에 넘긴 객체를 계속 고치면 저장되지 않는다")
    void changeAfterSave() {
        Observation log = Observation.start("05-returned");
        // #region returned
        tx.executeWithoutResult(status -> {
            Station input = new Station(new StationId("A", "S8"), "시장");
            stations.save(input);             // 돌려받은 객체를 버렸어요
            input.rename("중앙 시장");         // 관리되지 않는 객체를 고쳤어요
        });
        // #endregion
        log.line("DB의 이름 = %s", committedName("A", "S8")).sql().save();
        assertThat(committedName("A", "S8")).isEqualTo("시장");
    }
}
