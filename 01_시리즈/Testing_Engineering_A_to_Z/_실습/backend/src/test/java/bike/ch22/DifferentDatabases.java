package bike.ch22;

import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.*;
import java.util.*;

/** 같은 SQL을 네 DB에 보내고 무엇이 달라지는지 찍어요. 스프링은 쓰지 않아요. */
public class DifferentDatabases {
    // #region databases
    static Map<String, String[]> databases() {
        var my = new MySQLContainer("mysql:8.4");
        var pg = new PostgreSQLContainer("postgres:17");
        my.start();
        pg.start();
        var all = new LinkedHashMap<String, String[]>();
        all.put("H2", new String[]{"jdbc:h2:mem:a", "sa", ""});
        all.put("H2(MySQL 흉내)", new String[]{"jdbc:h2:mem:b;MODE=MySQL", "sa", ""});
        all.put("MySQL 8.4", new String[]{my.getJdbcUrl(), my.getUsername(), my.getPassword()});
        all.put("PostgreSQL 17", new String[]{pg.getJdbcUrl(), pg.getUsername(), pg.getPassword()});
        return all;
    }
    // #endregion

    interface Ask { String answer(Connection a, Connection b) throws SQLException; }

    static final Map<String, Ask> QUESTIONS = new LinkedHashMap<>();
    static {
        QUESTIONS.put("제품", (a, b) -> {
            // #region product
            DatabaseMetaData m = a.getMetaData();
            return m.getDatabaseProductName() + " " + m.getDatabaseProductVersion().split("[ (]")[0];
            // #endregion
        });
        QUESTIONS.put("k1 다음에 K1을 넣기", (a, b) -> {
            // #region letters
            run(a, "CREATE TABLE done (idem_key VARCHAR(64) NOT NULL UNIQUE)");
            run(a, "INSERT INTO done VALUES ('k1')");
            boolean same = failed(a, "INSERT INTO done VALUES ('K1')");
            return same ? "중복이라 거절" : "다른 키로 저장";
            // #endregion
        });
        QUESTIONS.put("중복 뒤에 같은 트랜잭션에서 조회", (a, b) -> {
            // #region after
            a.setAutoCommit(false);
            failed(a, "INSERT INTO done VALUES ('k1')");                // 중복 오류
            boolean stuck = failed(a, "SELECT COUNT(*) FROM done");     // 이어서 조회
            a.rollback();
            a.setAutoCommit(true);
            return stuck ? "거절. 되돌려야 함" : "됨";
            // #endregion
        });
        QUESTIONS.put("같은 트랜잭션에서 두 번 읽기", (a, b) -> {
            // #region twice
            run(a, "CREATE TABLE seen (n INT)");
            run(a, "INSERT INTO seen VALUES (7)");
            a.setAutoCommit(false);
            int first = one(a, "SELECT n FROM seen");
            run(b, "UPDATE seen SET n = 8");                            // 그 사이 다른 연결이 커밋
            int second = one(a, "SELECT n FROM seen");
            a.commit();
            a.setAutoCommit(true);
            return first + " → " + second;
            // #endregion
        });
        QUESTIONS.put("12:00:00.600을 저장하고 읽기", (a, b) -> {
            // #region time
            run(a, "CREATE TABLE held (at_time TIMESTAMP)");
            run(a, "INSERT INTO held VALUES (TIMESTAMP '2026-05-25 12:00:00.600')");
            return text(a, "SELECT at_time FROM held").substring(11);
            // #endregion
        });
        QUESTIONS.put("서울 시간으로 저장한 12:00을 UTC로 읽기", (a, b) -> {
            // #region zone
            run(a, "DELETE FROM held");
            zone(a, "Asia/Seoul", "+09:00");
            run(a, "INSERT INTO held VALUES (TIMESTAMP '2026-05-25 12:00:00')");
            zone(a, "UTC", "+00:00");
            return text(a, "SELECT at_time FROM held").substring(11);
            // #endregion
        });
        QUESTIONS.put("AUTO_INCREMENT로 표 만들기", (a, b) -> failed(a, "CREATE TABLE seq_log (seq BIGINT AUTO_INCREMENT PRIMARY KEY)") ? "문법 오류" : "됨");
    }

    public static void main(String[] args) throws SQLException {
        for (var db : databases().entrySet()) {
            String[] c = db.getValue();
            System.out.println(db.getKey());
            try (var a = DriverManager.getConnection(c[0], c[1], c[2]); var b = DriverManager.getConnection(c[0], c[1], c[2])) {
                for (var q : QUESTIONS.entrySet()) System.out.printf("  %s: %s%n", q.getKey(), q.getValue().answer(a, b));
            }
        }
    }

    /** 이 연결의 시간대를 바꿔요. 문법이 제품마다 달라요. */
    static void zone(Connection c, String name, String offset) throws SQLException {
        boolean mysql = c.getMetaData().getDatabaseProductName().equals("MySQL");
        run(c, mysql ? "SET time_zone = '" + offset + "'" : "SET TIME ZONE '" + name + "'");
    }
    static void run(Connection c, String sql) throws SQLException { try (var s = c.createStatement()) { s.execute(sql); } }
    static boolean failed(Connection c, String sql) { try { run(c, sql); return false; } catch (SQLException e) { return true; } }
    static String text(Connection c, String sql) throws SQLException { try (var s = c.createStatement(); var r = s.executeQuery(sql)) { r.next(); return r.getString(1); } }
    static int one(Connection c, String sql) throws SQLException { return Integer.parseInt(text(c, sql)); }
}
