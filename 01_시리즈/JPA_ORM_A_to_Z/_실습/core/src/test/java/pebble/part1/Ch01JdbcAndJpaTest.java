package pebble.part1;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import javax.sql.DataSource;

import pebble.LabTest;
import pebble.lab.Observation;
import pebble.station.Station;
import pebble.station.StationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 01장. 같은 조회와 수정을 JDBC와 JPA로 나란히 */
class Ch01JdbcAndJpaTest extends LabTest {

    @Autowired DataSource dataSource;

    // #region jdbc-type
    /** JDBC로 읽을 때 쓰는 평범한 Java 객체예요. 아무도 이 객체를 지켜보지 않아요. */
    static class StationRow {
        final String tenantId;
        final String stationId;
        String nameKo;

        StationRow(String tenantId, String stationId, String nameKo) {
            this.tenantId = tenantId;
            this.stationId = stationId;
            this.nameKo = nameKo;
        }
    }
    // #endregion

    // #region jdbc-find
    static StationRow find(Connection con, String tenantId,
            String stationId) throws SQLException {
        String sql = "select tenant_id, station_id, name_ko from station "
                + "where tenant_id = ? and station_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, tenantId);                       // 물음표를 값으로 채우고
            ps.setString(2, stationId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;                 // 행이 있는지 확인하고
                return new StationRow(rs.getString("tenant_id"),
                        // 열을 필드로 옮겨요
                        rs.getString("station_id"), rs.getString("name_ko"));
            }
        }
    }

    static int updateName(Connection con, StationRow row) throws SQLException {
        String sql = "update station set name_ko = ? where tenant_id = ? "
                + "and station_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, row.nameKo);
            ps.setString(2, row.tenantId);
            ps.setString(3, row.stationId);
            return ps.executeUpdate();                       // 바뀐 행 수를 돌려받아요
        }
    }
    // #endregion

    @Test @DisplayName("JDBC: 조회, 복사, 수정, UPDATE, 커밋을 전부 직접 한다")
    void withJdbc() throws SQLException {
        Observation log = Observation.start("01-jdbc");
        // #region jdbc-use
        try (Connection con = dataSource.getConnection()) {
            con.setAutoCommit(false);                        // 여기서 트랜잭션을 시작해요
            StationRow row = find(con, "A", "S1");
            row.nameKo = "가람역 2번 출구";   // 필드만 바꿔서는 아무 일도 없어요
            int changed = updateName(con, row);              // UPDATE를 직접 불러야 해요
            if (changed != 1) throw new IllegalStateException("대여소가 없어요");
            con.commit();                                    // 확정도 직접 해요
        }
        // #endregion
        log.sql().save();
        assertThat(committedName("A", "S1")).isEqualTo("가람역 2번 출구");
    }

    @Test @DisplayName("JPA: 조회하고 객체를 바꾸면 UPDATE는 Hibernate가 만든다")
    void withJpa() {
        Observation log = Observation.start("01-jpa");
        // #region jpa-use
        tx.executeWithoutResult(status -> {
            Station station = em.find(Station.class, new StationId("A", "S1"));
            station.rename("가람역 2번 출구");
        });
        // #endregion
        log.sql().save();
        assertThat(committedName("A", "S1")).isEqualTo("가람역 2번 출구");
    }

    @Test @DisplayName("두 번 읽으면: JDBC는 객체 둘, JPA는 같은 객체 하나")
    void identity() throws SQLException {
        Observation log = Observation.start("01-identity");
        // #region identity
        try (Connection con = dataSource.getConnection()) {
            StationRow first = find(con, "A", "S1");
            StationRow second = find(con, "A", "S1");
            log.line("JDBC  first == second  %s", first == second);
            first.nameKo = "바꾼 이름";   // second는 여전히 "가람역"이에요
            log.line("JDBC  second의 이름     %s", second.nameKo);
        }
        log.sql().line("");

        tx.executeWithoutResult(status -> {
            Station first = em.find(Station.class, new StationId("A", "S1"));
            Station second = em.find(Station.class, new StationId("A", "S1"));
            log.line("JPA   first == second  %s", first == second);
        });
        // #endregion
        log.sql().save();
    }
}
