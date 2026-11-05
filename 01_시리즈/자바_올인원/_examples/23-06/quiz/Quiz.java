import java.sql.*;
import java.util.*;

public class Quiz {
    static int count(Connection c) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT count(*) FROM t")) { rs.next(); return rs.getInt(1); }
    }

    public static void main(String[] args) throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:q", "sa", "")) {
            try (Statement st = c.createStatement()) { st.execute("CREATE TABLE t(id INT PRIMARY KEY, v INT)"); }

            try (PreparedStatement ps = c.prepareStatement("INSERT INTO t VALUES (?, ?)")) {
                ps.setInt(1, 1); ps.setInt(2, 10); ps.addBatch();
                ps.setInt(1, 2); ps.addBatch();
                ps.setInt(1, 3); ps.setInt(2, 30);
                int[] r = ps.executeBatch();
                System.out.println(r.length + " " + count(c));
            }

            try (PreparedStatement ps = c.prepareStatement("UPDATE t SET v = v + 1 WHERE v >= ?")) {
                ps.setInt(1, 10); ps.addBatch();
                ps.setInt(1, 100); ps.addBatch();
                System.out.println(Arrays.toString(ps.executeBatch()) + " " + ps.executeBatch().length);
            }

            try (PreparedStatement ps = c.prepareStatement("INSERT INTO t VALUES (?, 0)")) {
                for (int id : new int[] { 3, 1, 4 }) { ps.setInt(1, id); ps.addBatch(); }
                try { ps.executeBatch(); }
                catch (BatchUpdateException e) { System.out.println(Arrays.toString(e.getUpdateCounts()) + " " + count(c)); }
            }
        }
    }
}
