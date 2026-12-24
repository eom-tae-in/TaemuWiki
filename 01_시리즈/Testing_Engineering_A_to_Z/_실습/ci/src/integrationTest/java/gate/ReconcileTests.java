package gate;

import org.junit.jupiter.api.*;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.mysql.MySQLContainer;

import java.sql.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("database")
@Testcontainers(disabledWithoutDocker = true)       // 도커가 없으면 조용히 건너뛰어요
class ReconcileTests {
    @Container static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");
    static Connection db;

    @BeforeAll static void tables() throws Exception {
        db = DriverManager.getConnection(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        Reconcile.createTables(db);
        run("INSERT INTO reward_due VALUES ('A','R1','RETURN',200), ('A','R2','RETURN',200)");
    }
    @AfterAll static void close() throws Exception { db.close(); }
    static void run(String sql) throws SQLException { db.createStatement().executeUpdate(sql); }
    static List<String> found(String grants) throws SQLException {
        run("DELETE FROM grant_import"); run("INSERT INTO grant_import VALUES " + grants);
        return Reconcile.find(db).stream().map(Reconcile.Finding::toString).toList();
    }

    // #region d05
    @Test void D05_합계가_같아도_중복과_누락을_찾는다() throws Exception {
        var found = found("(1,'A','R1','RETURN',200), (2,'A','R1','RETURN',200)");
        assertTrue(Reconcile.sameTotals(db));                   // 전체 건수와 점수는 같아요
        assertEquals(List.of("A/R1 예정 200점, 실제 2건 400점: 중복",
                "A/R2 예정 200점, 실제 0건 0점: 누락"), found);
    }
    // #endregion
    // #region variants
    @Test void D05_맞는_자료는_0건이다() throws Exception {
        assertEquals(List.of(), found("(1,'A','R1','RETURN',200), (2,'A','R2','RETURN',200)"));
    }
    @Test void D05_다른_지역의_R1과_섞이지_않는다() throws Exception {
        assertEquals(List.of("B/R1 예정 없음, 실제 1건 200점: 예정 없음"), found(
                "(1,'A','R1','RETURN',200), (2,'A','R2','RETURN',200), (3,'B','R1','RETURN',200)"));
    }
    @Test void D05_1점이_모자라도_찾는다() throws Exception {
        assertEquals(List.of("A/R2 예정 200점, 실제 1건 199점: 금액 다름"),
                found("(1,'A','R1','RETURN',200), (2,'A','R2','RETURN',199)"));
    }
    @Test void D05_합이_맞아도_두_건이면_찾는다() throws Exception {
        assertEquals(List.of("A/R1 예정 200점, 실제 2건 200점: 중복"), found(
                "(1,'A','R1','RETURN',100), (2,'A','R1','RETURN',100), (3,'A','R2','RETURN',200)"));
    }
    // #endregion
}
