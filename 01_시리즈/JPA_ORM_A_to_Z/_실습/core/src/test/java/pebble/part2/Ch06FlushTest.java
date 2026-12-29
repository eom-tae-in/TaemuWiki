package pebble.part2;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.FlushModeType;
import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 06장. 값은 바뀌었는데 UPDATE는 왜 뒤늦게 나갈까? */
class Ch06FlushTest extends LabTest {

    static final StationId A_S1 = new StationId("A", "S1");

    @Test @DisplayName("바꾸지 않았거나 원래 값으로 되돌리면 UPDATE가 없다")
    void noChange() {
        Observation log = Observation.start("06-nochange");
        // #region nochange
        tx.executeWithoutResult(s -> em.find(Station.class, A_S1));
        log.line("읽기만 함:             UPDATE %d번", SqlTrace.count("update"));
        SqlTrace.clear();

        tx.executeWithoutResult(s -> em.find(Station.class, A_S1).rename("가람역"));
        log.line("같은 값을 다시 넣음:   UPDATE %d번", SqlTrace.count("update"));
        SqlTrace.clear();

        tx.executeWithoutResult(s -> {
            Station station = em.find(Station.class, A_S1);
            station.rename("임시"); station.rename("가람역");
        });
        log.line("바꿨다가 되돌림:       UPDATE %d번", SqlTrace.count("update"));
        SqlTrace.clear();

        tx.executeWithoutResult(s -> {
            Station station = em.find(Station.class, A_S1);
            station.rename("1차"); station.rename("2차"); station.rename("3차");
        });
        log.line("세 번 바꿈:            UPDATE %d번, 저장된 이름 = %s", SqlTrace.count("update"), committedName("A", "S1"));
        // #endregion
        log.save();
    }

    @Test @DisplayName("어떤 조회가 먼저 flush를 일으키나")
    void whichQueriesFlush() {
        Observation log = Observation.start("06-autoflush");
        // #region autoflush
        measure(log, "같은 표를 읽는 JPQL", () ->
                em.createQuery("select s.nameKo from Station s where s.id = :id")
                        .setParameter("id", A_S1).getSingleResult());
        measure(log, "다른 표만 읽는 JPQL", () ->
                em.createQuery("select count(b) from Bike b").getSingleResult());
        measure(log, "find로 다른 대여소 읽기", () ->
                em.find(Station.class, new StationId("A", "S2")).getNameKo());
        measure(log, "네이티브 SQL (다른 표)", () ->
                em.createNativeQuery("select count(*) from bike").getSingleResult());
        measure(log, "JdbcTemplate (같은 표)", () -> jdbc.queryForObject(
                "select name_ko from station where tenant_id = 'A' "
                        + "and station_id = 'S1'", String.class));
        measure(log, "FlushMode COMMIT + 같은 표 JPQL", () ->
                em.createQuery("select s.nameKo from Station s where s.id = :id")
                        .setParameter("id", A_S1)
                        .setFlushMode(FlushModeType.COMMIT).getSingleResult());
        // #endregion
        log.save();
    }

    // #region measure
    private void measure(Observation log, String name,
            java.util.function.Supplier<Object> query) {
        tx.executeWithoutResult(status -> {
            // 바꾸기만 하고 flush는 부르지 않아요
            em.find(Station.class, A_S1).rename("새 이름");
            SqlTrace.clear();
            Object result = query.get();
            log.line("%s: 조회 전에 UPDATE가 나갔나 %s, 조회 결과 = %s",
                    name, SqlTrace.count("update") > 0 ? "예" : "아니요", result);
            status.setRollbackOnly();   // 다음 실험을 위해 되돌려요
        });
    }
    // #endregion

    @Test @DisplayName("JdbcTemplate으로 읽기 전에는 직접 flush해야 한다")
    void flushBeforeJdbc() {
        tx.executeWithoutResult(status -> {
            // #region flush-before-jdbc
            em.find(Station.class, A_S1).rename("새 이름");
            em.flush();   // JDBC는 영속성 컨텍스트를 몰라서 우리가 맞춰 줘야 해요
            String name = jdbc.queryForObject(
                    "select name_ko from station where tenant_id = 'A' "
                            + "and station_id = 'S1'", String.class);
            // #endregion
            assertThat(name).isEqualTo("새 이름");
        });
    }
}
