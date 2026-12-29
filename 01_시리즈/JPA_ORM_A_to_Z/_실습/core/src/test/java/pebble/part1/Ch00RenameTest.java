package pebble.part1;

import static org.assertj.core.api.Assertions.assertThat;

import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 00장. UPDATE가 보였는데 왜 이름은 그대로일까? 실험 A1~A4 */
class Ch00RenameTest extends LabTest {

    @AfterEach
    void otherTenantIsUntouched() {
        assertThat(committedName("B", "S1")).isEqualTo("강변");
    }

    @Test @DisplayName("A1: save 없이 이름만 바꾸고 커밋하면 저장된다")
    void a1_dirtyCheckingThenCommit() {
        Observation log = Observation.start("00-A1");
        // #region a1
        tx.executeWithoutResult(status -> {
            Station station = em.find(Station.class, new StationId("A", "S1"));
            station.rename("가람역 2번 출구");
            log.line("rename 직후  Java 객체의 이름 = %s, 지금까지 UPDATE %d번",
                    station.getNameKo(), SqlTrace.count("update"));
        });
        // #endregion
        long updates = SqlTrace.count("update");
        log.line("").line("이 트랜잭션에서 DB로 간 것").sql();
        log.line("").line("새 트랜잭션에서 읽은 이름 = %s", committedName("A", "S1")).save();

        assertThat(updates).isEqualTo(1);
        assertThat(committedName("A", "S1")).isEqualTo("가람역 2번 출구");
    }

    @Test @DisplayName("A2: flush로 UPDATE가 나가도 롤백하면 원래 이름이다")
    void a2_flushThenRollback() {
        Observation log = Observation.start("00-A2");
        // #region a2
        tx.executeWithoutResult(status -> {
            Station station = em.find(Station.class, new StationId("A", "S1"));
            station.rename("가람역 2번 출구");
            em.flush();                       // 바뀐 내용을 SQL로 보내요. 확정은 아니에요
            long updates = SqlTrace.count("update");
            String inside = SqlTrace.verify(() -> jdbc.queryForObject(
                    "select name_ko from station where tenant_id = ? and station_id = ?",
                    String.class, "A", "S1"));   // 같은 연결, 같은 트랜잭션에서 읽어요
            log.line("flush 직후   UPDATE %d번, 같은 트랜잭션에서 읽은 이름 = %s",
                    updates, inside);
            assertThat(updates).isEqualTo(1);
            assertThat(inside).isEqualTo("가람역 2번 출구");
            status.setRollbackOnly();         // 끝날 때 롤백하라고 표시해요
        });

        String actual = committedName("A", "S1");
        assertThat(actual).isEqualTo("가람역");
        // #endregion
        log.line("").line("이 트랜잭션에서 DB로 간 것").sql();
        log.line("").line("새 트랜잭션에서 읽은 이름 = %s", actual).save();
    }

    @Test @DisplayName("A3: 관리에서 떼어 낸 객체를 바꾸면 아무 일도 없다")
    void a3_detachThenRename() {
        Observation log = Observation.start("00-A3");
        // #region a3
        tx.executeWithoutResult(status -> {
            Station station = em.find(Station.class, new StationId("A", "S1"));
            em.detach(station);   // 영속성 컨텍스트가 더는 이 객체를 보지 않아요
            station.rename("가람역 2번 출구");
            log.line("rename 직후  Java 객체의 이름 = %s, em.contains = %s",
                    station.getNameKo(), em.contains(station));
        });
        // #endregion
        long updates = SqlTrace.count("update");
        log.line("").line("이 트랜잭션에서 DB로 간 것").sql();
        log.line("").line("새 트랜잭션에서 읽은 이름 = %s", committedName("A", "S1")).save();

        assertThat(updates).isZero();
        assertThat(committedName("A", "S1")).isEqualTo("가람역");
    }

    @Test @DisplayName("A4: merge가 돌려준 객체만 관리되고 원본은 여전히 준영속이다")
    void a4_mergeReturnsAnotherObject() {
        Observation log = Observation.start("00-A4");
        // #region a4
        Station original = tx.execute(status ->
                // 트랜잭션이 끝나 준영속이 돼요
                em.find(Station.class, new StationId("A", "S1")));
        SqlTrace.clear();
        original.rename("변경 1");

        tx.executeWithoutResult(status -> {
            Station managed = em.merge(original);
            original.rename("변경 2");         // merge가 끝난 뒤 원본만 바꿔요

            log.line("원본 == 반환 객체        %s", original == managed);
            log.line("em.contains(원본)        %s, 이름 = %s", em.contains(original),
                    original.getNameKo());
            log.line("em.contains(반환 객체)   %s, 이름 = %s", em.contains(managed),
                    managed.getNameKo());
        });
        // #endregion
        log.line("").line("두 번째 트랜잭션에서 DB로 간 것").sql();
        log.line("").line("새 트랜잭션에서 읽은 이름 = %s", committedName("A", "S1")).save();

        assertThat(committedName("A", "S1")).isEqualTo("변경 1");
    }

    @Test @DisplayName("A4 후속: 반환 객체를 바꾸면 그 이름이 저장된다")
    void a4_followUp_changeManagedCopy() {
        Observation log = Observation.start("00-A4b");
        Station original = tx.execute(status -> em.find(Station.class, new StationId("A", "S1")));
        SqlTrace.clear();
        original.rename("변경 1");
        // #region a4b
        tx.executeWithoutResult(status -> {
            Station managed = em.merge(original);
            managed.rename("변경 3");          // 이번에는 관리되는 쪽을 바꿔요
        });
        // #endregion
        log.sql().line("").line("새 트랜잭션에서 읽은 이름 = %s", committedName("A", "S1")).save();
        assertThat(committedName("A", "S1")).isEqualTo("변경 3");
    }
}
