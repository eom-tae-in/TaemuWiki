package pebble.part1;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import pebble.LabTest;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/** 03장. 로그 한 줄로 어디까지 알 수 있을까? */
class Ch03ObserveTest extends LabTest {

    @Test @DisplayName("Hibernate 로그에는 SQL과 바인딩이 보이지만 commit은 보이지 않는다")
    void hibernateLog() {
        Observation log = Observation.start("03-log");
        Logger sql = (Logger) LoggerFactory.getLogger("org.hibernate.SQL");
        Logger bind = (Logger) LoggerFactory.getLogger("org.hibernate.orm.jdbc.bind");
        ListAppender<ILoggingEvent> lines = new ListAppender<>();
        lines.start();
        for (Logger l : List.of(sql, bind)) { l.setLevel(Level.TRACE); l.addAppender(lines); }
        try {
            for (boolean rollback : new boolean[] {false, true}) {
                lines.list.clear();
                tx.executeWithoutResult(status -> {
                    em.find(Station.class, new StationId("A", "S1")).rename(rollback ? "취소될 이름" : "저장될 이름");
                    em.flush();
                    if (rollback) status.setRollbackOnly();
                });
                log.line(rollback ? "--- 롤백한 실행 ---" : "--- 커밋한 실행 ---");
                lines.list.forEach(e -> log.line("%-5s %-28s %s", e.getLevel(), e.getLoggerName(), e.getFormattedMessage()));
                log.line("");
            }
        } finally {
            for (Logger l : List.of(sql, bind)) { l.setLevel(null); l.detachAppender(lines); }
        }
        log.save();
    }

    @Test @DisplayName("같은 INSERT 세 건을 도구마다 다르게 센다")
    void whatEachToolCounts() {
        Observation log = Observation.start("03-counters");
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();                                       // 준비 과정에서 센 값은 버려요
        if (LabDb.isMySql()) {
            jdbc.execute("set global log_output = 'TABLE'");
            jdbc.execute("truncate table mysql.general_log");
            jdbc.execute("set global general_log = 'ON'");
        }
        SqlTrace.clear();
        // #region batch
        tx.executeWithoutResult(status -> {
            // INSERT를 묶어 보내라고 해요 (28장)
            em.unwrap(Session.class).setJdbcBatchSize(10);
            for (int i = 1; i <= 3; i++) {
                em.persist(new Station(new StationId("A", "T" + i), "임시 " + i));
            }
        });
        // #endregion
        log.line("persist 호출                         3번");
        log.line("엔티티 INSERT 수 (Statistics)        %d", stats.getEntityInsertCount());
        log.line("준비한 문장 수 (Statistics)          %d", stats.getPrepareStatementCount());
        log.line("JDBC 실행 횟수 (JdbcSpy)             %d", SqlTrace.count("insert"));
        if (LabDb.isMySql()) {
            Integer server = SqlTrace.verify(() -> {
                jdbc.execute("set global general_log = 'OFF'");
                return jdbc.queryForObject("""
                        select count(*) from mysql.general_log
                        where command_type in ('Query', 'Execute')
                          and convert(argument using utf8mb4) like 'insert into station%'""", Integer.class);
            });
            log.line("DB가 받은 INSERT 문 (general log)    %d", server);
            assertThat(server).isEqualTo(3);
        }
        log.line("").sql().save();
        assertThat(stats.getEntityInsertCount()).isEqualTo(3);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test @DisplayName("검증용 SELECT를 섞으면 집계가 틀어진다")
    void verificationPollutesCount() {
        Observation log = Observation.start("03-verify");
        // #region verify
        em.find(Station.class, new StationId("A", "S1"));   // 업무 SQL 1번
        // 내가 확인하려고 던진 SQL
        jdbc.queryForObject("select count(*) from station", Integer.class);
        long mixed = SqlTrace.sqlCount();

        SqlTrace.clear();
        em.find(Station.class, new StationId("A", "S1"));
        SqlTrace.verify(() ->
                jdbc.queryForObject("select count(*) from station", Integer.class));
        long separated = SqlTrace.sqlCount();
        // #endregion
        log.line("섞어서 셈     %d번", mixed).line("검증을 뺌     %d번", separated).save();
        assertThat(mixed).isEqualTo(2);
        assertThat(separated).isEqualTo(1);
    }
}
