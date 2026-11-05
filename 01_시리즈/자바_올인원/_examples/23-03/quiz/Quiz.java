import java.sql.*;
import java.util.*;

public class Quiz {
    static int count(PreparedStatement ps) throws SQLException { try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); } }

    static List<String> names(PreparedStatement ps) throws SQLException {
        List<String> r = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) { while (rs.next()) r.add(rs.getString(1)); }
        return r;
    }

    public static void main(String[] args) throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:q", "sa", "")) {
            try (Statement st = c.createStatement()) {
                st.execute("CREATE TABLE u(name VARCHAR(20), memo VARCHAR(20))");
                st.execute("INSERT INTO u VALUES ('kim', NULL), ('lee', 'vip'), ('O''Brien', 'vip')");
            }
            try (PreparedStatement eq = c.prepareStatement("SELECT count(*) FROM u WHERE memo = ?");
                 PreparedStatement same = c.prepareStatement("SELECT count(*) FROM u WHERE memo IS NOT DISTINCT FROM ?")) {
                eq.setString(1, null);
                int a = count(eq);
                eq.setString(1, "vip");
                int b = count(eq);
                same.setNull(1, Types.VARCHAR);
                System.out.println(a + " " + b + " " + count(same));
            }
            try (PreparedStatement ps = c.prepareStatement("SELECT name FROM u WHERE name = ? OR memo = ? ORDER BY name")) {
                ps.setString(1, "kim");
                ps.setString(2, "none");
                List<String> first = names(ps);
                ps.setString(1, "O'Brien");
                List<String> second = names(ps);
                System.out.println(first + " " + second);
                ps.clearParameters();
                ps.setString(1, "kim");
                try { names(ps); } catch (SQLException e) { System.out.println(e.getClass().getSimpleName() + " " + e.getSQLState()); }
            }
        }
    }
}
