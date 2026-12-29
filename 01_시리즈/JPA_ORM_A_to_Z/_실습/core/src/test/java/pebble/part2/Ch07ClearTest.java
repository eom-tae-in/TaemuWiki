package pebble.part2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 07장. clear를 했더니 무엇이 사라졌을까? */
class Ch07ClearTest extends LabTest {

    static final StationId A_S1 = new StationId("A", "S1");

    @Test @DisplayName("clear와 flush의 순서가 저장 여부를 가른다")
    void clearAndFlushOrder() {
        Observation log = Observation.start("07-order");
        // #region order
        tx.executeWithoutResult(status -> {
            em.find(Station.class, A_S1).rename("먼저 clear");
            em.clear();                       // 아직 SQL로 나가지 않은 변경을 잊어버려요
            em.flush();                       // 작업대가 비어서 보낼 것이 없어요
        });
        log.line("clear → flush: UPDATE %d번, 저장된 이름 = %s",
                SqlTrace.count("update"), committedName("A", "S1"));
        SqlTrace.clear();

        tx.executeWithoutResult(status -> {
            em.find(Station.class, A_S1).rename("먼저 flush");
            em.flush();                       // 먼저 내보내고
            em.clear();                       // 비워요
        });
        log.line("flush → clear: UPDATE %d번, 저장된 이름 = %s",
                SqlTrace.count("update"), committedName("A", "S1"));
        // #endregion
        log.save();
    }

    @Test @DisplayName("clear는 전부, detach는 하나, refresh는 DB 값으로 되돌리기")
    void scopes() {
        Observation log = Observation.start("07-scope");
        // #region scope
        tx.executeWithoutResult(status -> {
            Station s1 = em.find(Station.class, A_S1);
            Station s2 = em.find(Station.class, new StationId("A", "S2"));
            em.detach(s1);
            log.line("detach(s1) 뒤   s1 관리 %s, s2 관리 %s", em.contains(s1),
                    em.contains(s2));
            em.clear();
            log.line("clear() 뒤      s1 관리 %s, s2 관리 %s", em.contains(s1),
                    em.contains(s2));

            Station s3 = em.find(Station.class, new StationId("A", "S3"));
            s3.rename("잘못 입력한 이름");
            em.refresh(s3);                   // DB에서 다시 읽어 와서 덮어써요
            log.line("refresh(s3) 뒤  이름 = %s, 관리 %s", s3.getNameKo(),
                    em.contains(s3));
        });
        // #endregion
        log.line("UPDATE %d번", SqlTrace.count("update")).save();
    }

    @Test @DisplayName("롤백해도 Java 객체의 값과 상태는 되돌아오지 않는다")
    void afterRollback() {
        Observation log = Observation.start("07-rollback");
        // #region rollback
        Station[] kept = new Station[1];
        tx.executeWithoutResult(status -> {
            kept[0] = em.find(Station.class, A_S1);
            kept[0].rename("취소될 이름");
            em.flush();
            status.setRollbackOnly();
        });
        log.line("롤백 뒤 Java 객체의 이름 = %s", kept[0].getNameKo());
        log.line("롤백 뒤 DB의 이름        = %s", committedName("A", "S1"));
        // #endregion
        log.save();
        assertThat(kept[0].getNameKo()).isEqualTo("취소될 이름");
    }

    @Test @DisplayName("remove는 flush 때 DELETE가 되고, 커밋 전이면 persist로 취소할 수 있다")
    void remove() {
        Observation log = Observation.start("07-remove");
        // #region remove
        tx.executeWithoutResult(status -> {
            // 대여 기록이 없는 공원
            Station park = em.find(Station.class, new StationId("A", "S4"));
            em.remove(park);
            log.line("remove 직후: contains=%s, DELETE %d번", em.contains(park),
                    SqlTrace.count("delete"));
            em.persist(park);                 // 삭제 표시를 거둬요
            log.line("다시 persist: contains=%s", em.contains(park));
        });
        log.line("커밋 뒤 DELETE %d번, 이름 = %s", SqlTrace.count("delete"),
                committedName("A", "S4"));
        SqlTrace.clear();

        tx.executeWithoutResult(status ->
                em.remove(em.find(Station.class, new StationId("A", "S4"))));
        log.line("remove 후 커밋: DELETE %d번", SqlTrace.count("delete"));
        // #endregion
        log.save();
    }

    @Test @DisplayName("닫힌 EntityManager는 쓸 수 없지만 읽어 둔 값은 남는다")
    void close() {
        Observation log = Observation.start("07-close");
        // #region close
        EntityManager own = emf.createEntityManager();
        Station station = own.find(Station.class, A_S1);
        own.close();
        log.line("닫은 뒤에도 읽어 둔 이름은 보여요: %s", station.getNameKo());
        assertThatThrownBy(() -> own.find(Station.class, A_S1))
                .satisfies(e -> log.line("닫은 뒤 find: %s", e.getClass().getSimpleName()));
        // #endregion
        log.save();
    }
}
