import java.math.BigDecimal;
import java.sql.*;
import java.time.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:q", "sa", "")) {
            try (Statement st = c.createStatement()) { st.execute("CREATE TABLE pay(id INT PRIMARY KEY, amt DECIMAL(10,2), paid TIMESTAMP, memo VARCHAR(3))"); }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO pay VALUES (?, ?, ?, ?)")) {
                ps.setInt(1, 1); ps.setBigDecimal(2, new BigDecimal("2.675")); ps.setObject(3, LocalDateTime.of(2026, 2, 1, 8, 30)); ps.setString(4, "카드");
                ps.executeUpdate();
                ps.setInt(1, 2); ps.setDouble(2, 2.675); ps.setString(4, "현금결제");
                try { ps.executeUpdate(); } catch (SQLException e) { System.out.println(e.getSQLState()); }
                ps.setString(4, "현금");
                ps.executeUpdate();
            }
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT amt FROM pay ORDER BY id")) {
                rs.next();
                BigDecimal a = rs.getBigDecimal(1);
                rs.next();
                BigDecimal b = rs.getBigDecimal(1);
                System.out.println(a + " " + b + " " + a.equals(b));
            }
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT count(*) FROM pay WHERE paid >= TIMESTAMP '2026-02-01 00:00:00'")) {
                rs.next();
                System.out.print(rs.getInt(1) + " ");
            }
            ZonedDateTime kst = LocalDateTime.of(2026, 2, 1, 8, 30).atZone(ZoneId.of("Asia/Seoul"));
            System.out.println(kst.withZoneSameInstant(ZoneOffset.UTC).getMonthValue());
        }
    }
}
