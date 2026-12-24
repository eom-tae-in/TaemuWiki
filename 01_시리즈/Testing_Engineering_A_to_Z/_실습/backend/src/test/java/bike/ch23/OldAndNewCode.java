package bike.ch23;

import org.testcontainers.mysql.MySQLContainer;

import java.sql.*;
import java.util.*;

/** buyer라는 칸을 rider_id로 바꾸는 동안 옛 코드와 새 코드가 함께 돌아요. */
public class OldAndNewCode {
    // #region changes
    static final Map<String, String> CHANGES = new LinkedHashMap<>();
    static {
        CHANGES.put("바꾸기 전", "SELECT 1");
        CHANGES.put("이름을 바로 바꿈", "ALTER TABLE pass_sale RENAME COLUMN buyer TO rider_id");
        CHANGES.put("필수 칸을 더함", "ALTER TABLE pass_sale ADD rider_id VARCHAR(24) NOT NULL");
        CHANGES.put("비워도 되는 칸을 더함", "ALTER TABLE pass_sale ADD rider_id VARCHAR(24) NULL");
        CHANGES.put("옛 칸도 비워도 되게", "ALTER TABLE pass_sale ADD rider_id VARCHAR(24) NULL,"
                + " MODIFY buyer VARCHAR(24) NULL");
        CHANGES.put("옛 칸을 지움", "ALTER TABLE pass_sale RENAME COLUMN buyer TO rider_id");
    }
    // #endregion
    // #region codes
    static final String OLD_CODE =
            "INSERT INTO pass_sale (sale_id, order_no, buyer, won) VALUES (?, 'O', 'U1', 9900)";
    static final String NEW_CODE = """
            INSERT INTO pass_sale (sale_id, order_no, buyer, rider_id, won)
            VALUES (?, 'O', 'U1', 'U1', 9900)""";       // 옮기는 동안은 두 칸에 다 적어요
    static final String NEW_ONLY =
            "INSERT INTO pass_sale (sale_id, order_no, rider_id, won) VALUES (?, 'O', 'U1', 9900)";
    // #endregion

    public static void main(String[] args) throws SQLException {
        try (var db = new MySQLContainer("mysql:8.4")) {
            db.start();
            try (var c = DriverManager.getConnection(db.getJdbcUrl(), db.getUsername(), db.getPassword())) {
                System.out.printf("%s | %s | %s | %s%n", "표의 모양", "옛 코드", "두 칸에 적는 코드", "새 칸만 쓰는 코드");
                for (var change : CHANGES.entrySet()) {
                    run(c, "DROP TABLE IF EXISTS pass_sale");
                    run(c, "CREATE TABLE pass_sale (sale_id VARCHAR(24) PRIMARY KEY, order_no VARCHAR(24) NOT NULL, buyer VARCHAR(24) NOT NULL, won INTEGER NOT NULL)");
                    run(c, "INSERT INTO pass_sale VALUES ('S0', 'O0', 'U0', 9900)");
                    run(c, change.getValue());
                    System.out.printf("%s | %s | %s | %s%n", change.getKey(), write(c, OLD_CODE, "S1"), write(c, NEW_CODE, "S2"), write(c, NEW_ONLY, "S3"));
                }
            }
        }
    }
    static String write(Connection c, String sql, String id) {
        try (var s = c.prepareStatement(sql)) { s.setString(1, id); s.executeUpdate(); return "저장"; }
        catch (SQLException e) { return "실패"; }
    }
    static void run(Connection c, String sql) throws SQLException { try (var s = c.createStatement()) { s.execute(sql); } }
}
