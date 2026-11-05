import java.sql.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:q", "sa", "");
             Statement st = c.createStatement()) {
            st.execute("CREATE TABLE t(id INT PRIMARY KEY, score INT, name VARCHAR(10))");
            int n = st.executeUpdate("INSERT INTO t VALUES (1, 0, 'kim'), (2, NULL, NULL), (3, 7, '')");
            System.out.print(n + " ");
            try (ResultSet rs = st.executeQuery("SELECT score, name FROM t ORDER BY id")) {
                while (rs.next()) {
                    int s = rs.getInt(1);
                    boolean sNull = rs.wasNull();
                    String name = rs.getString(2);
                    System.out.print(s + (sNull ? "N" : "") + "/" + (name == null ? "null" : name.isEmpty() ? "빈" : name) + " ");
                }
            }
            System.out.println();
            try (ResultSet rs = st.executeQuery("SELECT count(*), count(score), sum(score), avg(score) FROM t")) {
                rs.next();
                System.out.println(rs.getInt(1) + " " + rs.getInt(2) + " " + rs.getInt(3) + " " + rs.getObject(4));
            }
            System.out.println(st.executeUpdate("UPDATE t SET score = score + 1") + " " + st.executeUpdate("DELETE FROM t WHERE score IS NULL"));
        }
    }
}
