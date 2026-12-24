package bike.answers;

import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.*;
import java.util.*;

/** 연습문제 22와 23. 세 DB에서 나눗셈, 빈 값의 자리, 필수 칸 더하기를 실행해요. */
public class Part6Databases {
    public static void main(String[] args) throws SQLException {
        try (var my = new MySQLContainer("mysql:8.4"); var pg = new PostgreSQLContainer("postgres:17")) {
            my.start(); pg.start();
            var all = new LinkedHashMap<String, String[]>();
            all.put("H2", new String[]{"jdbc:h2:mem:p6", "sa", ""});
            all.put("MySQL", new String[]{my.getJdbcUrl(), my.getUsername(), my.getPassword()});
            all.put("PostgreSQL", new String[]{pg.getJdbcUrl(), pg.getUsername(), pg.getPassword()});
            for (var db : all.entrySet()) try (var c = DriverManager.getConnection(db.getValue()[0], db.getValue()[1], db.getValue()[2])) {
                System.out.println(db.getKey());
                System.out.println("  750 / 100 = " + text(c, "SELECT 750 / 100"));
                run(c, "CREATE TABLE ride (ride_no VARCHAR(8), returned_at TIMESTAMP NULL)");
                run(c, "INSERT INTO ride VALUES ('반납함', TIMESTAMP '2026-05-25 12:00:00'), ('타는 중', NULL)");
                System.out.println("  반납 시각 순서의 첫 줄: " + text(c, "SELECT ride_no FROM ride ORDER BY returned_at"));
                run(c, "CREATE TABLE member (member_id VARCHAR(8) PRIMARY KEY)");
                run(c, "INSERT INTO member VALUES ('U1')");
                System.out.println("  필수 칸 더하기: " + tried(c, "ALTER TABLE member ADD phone VARCHAR(20) NOT NULL"));
                System.out.println("  있던 회원의 전화번호: " + tried2(c));
                System.out.println("  옛 코드의 가입: " + tried(c, "INSERT INTO member (member_id) VALUES ('U2')"));
            }
        }
    }
    static String tried2(Connection c) { try { return "\"" + text(c, "SELECT phone FROM member WHERE member_id = 'U1'") + "\""; } catch (SQLException e) { return "칸이 없음"; } }
    static String tried(Connection c, String sql) { try { run(c, sql); return "됨"; } catch (SQLException e) { return "실패. " + e.getMessage().lines().findFirst().orElse(""); } }
    static void run(Connection c, String sql) throws SQLException { try (var s = c.createStatement()) { s.execute(sql); } }
    static String text(Connection c, String sql) throws SQLException { try (var s = c.createStatement(); var r = s.executeQuery(sql)) { r.next(); return r.getString(1); } }
}
