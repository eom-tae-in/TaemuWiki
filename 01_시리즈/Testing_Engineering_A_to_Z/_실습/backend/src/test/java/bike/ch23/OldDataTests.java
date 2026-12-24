package bike.ch23;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.*;
import org.junit.jupiter.params.provider.*;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.*;
import java.util.*;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;

/** 이미 쓰던 데이터가 있는 DB에 새 변경을 적용해 봐요. */
@ParameterizedClass @MethodSource("databases")
class OldDataTests {
    static final MySQLContainer MY = new MySQLContainer("mysql:8.4").withUsername("root").withPassword("root");
    static final PostgreSQLContainer PG = new PostgreSQLContainer("postgres:17");
    static Stream<Arguments> databases() { return Stream.of(Arguments.argumentSet("MySQL", MY), Arguments.argumentSet("PostgreSQL", PG)); }

    @Parameter JdbcDatabaseContainer<?> db;
    String url;
    Connection c;

    @BeforeEach void fresh(TestInfo t) throws SQLException {
        db.start();
        String name = "t" + Math.abs(t.getTestMethod().orElseThrow().getName().hashCode());
        try (var admin = DriverManager.getConnection(db.getJdbcUrl(), db.getUsername(), db.getPassword())) { run(admin, "CREATE DATABASE " + name); }
        url = db.getJdbcUrl().replaceFirst("/test\\b", "/" + name);
        c = DriverManager.getConnection(url, db.getUsername(), db.getPassword());
    }
    @AfterEach void close() throws SQLException { c.close(); }

    // #region flyway
    Flyway flyway(String target) {
        return Flyway.configure().dataSource(url, db.getUsername(), db.getPassword())
                .locations("ch23/sales").target(target).load();
    }
    // #endregion

    // #region empty
    @Test void 빈_DB에_처음부터_만든다() throws SQLException {
        flyway("2").migrate();
        assertThat(columns()).contains("memo");
    }
    // #endregion

    // #region old
    @Test void 이미_팔린_기록이_있는_DB에_적용한다() throws SQLException {
        flyway("1").migrate();                                          // 지금 운영의 모양
        sale("S1", "O1"); sale("S2", "O1"); sale("S3", "O2");           // O1이 두 번 팔렸어요

        assertThatThrownBy(() -> flyway("2").migrate())
                .isInstanceOf(FlywayException.class);
        System.out.println("  memo 칸: " + memo() + ", 적용 이력: " + history());
        run(c, "DELETE FROM pass_sale WHERE sale_id = 'S2'");           // 중복을 치우고
        System.out.println("  다시 적용: " + again());
    }
    // #endregion

    // #region find
    @Test void 적용하기_전에_중복을_찾는다() throws SQLException {
        flyway("1").migrate();
        sale("S1", "O1"); sale("S2", "O1"); sale("S3", "O2");

        String twice = text("""
                SELECT order_no FROM pass_sale
                GROUP BY order_no HAVING COUNT(*) > 1""");
        assertThat(twice).isEqualTo("O1");
    }
    // #endregion

    // #region edited
    @Test void 이미_적용한_파일을_고치면_멈춘다() {
        flyway("1").migrate();
        var edited = Flyway.configure().dataSource(url, db.getUsername(), db.getPassword())
                .locations("ch23/edited").load();       // V1의 글자를 몰래 바꿨어요

        assertThatThrownBy(edited::migrate).hasMessageContaining("checksum mismatch");
    }
    // #endregion

    String memo() throws SQLException { return columns().contains("memo") ? "남음" : "없음"; }
    String history() throws SQLException {
        String failed = text("SELECT COUNT(*) FROM flyway_schema_history WHERE version = '2'");
        return failed.equals("0") ? "V2가 없음" : "V2가 실패로 적힘";
    }
    String again() {
        try { flyway("2").migrate(); return "성공"; }
        catch (FlywayException e) { return "거절. " + e.getMessage().lines().filter(l -> l.contains("failed migration")).findFirst().orElse(e.getMessage()); }
    }
    void sale(String id, String order) throws SQLException { run(c, "INSERT INTO pass_sale (sale_id, order_no, buyer, won) VALUES ('" + id + "', '" + order + "', 'U1', 9900)"); }
    List<String> columns() throws SQLException {
        var names = new ArrayList<String>();
        try (var r = c.getMetaData().getColumns(c.getCatalog(), null, "pass_sale", null)) { while (r.next()) names.add(r.getString("COLUMN_NAME")); }
        return names;
    }
    String text(String sql) throws SQLException { try (var s = c.createStatement(); var r = s.executeQuery(sql)) { r.next(); return r.getString(1); } }
    static void run(Connection c, String sql) throws SQLException { try (var s = c.createStatement()) { s.execute(sql); } }
}
