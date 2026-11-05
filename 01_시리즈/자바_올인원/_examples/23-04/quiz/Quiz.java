import java.sql.*;

public class Quiz {
    static int count(Connection c) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT count(*) FROM t")) { rs.next(); return rs.getInt(1); }
    }

    static void insert(Connection c, int id) throws SQLException {
        try (Statement st = c.createStatement()) { st.executeUpdate("INSERT INTO t VALUES (" + id + ")"); }
    }

    public static void main(String[] args) throws Exception {
        String url = "jdbc:h2:mem:q;DB_CLOSE_DELAY=-1";
        try (Connection other = DriverManager.getConnection(url, "sa", "")) {
            try (Statement st = other.createStatement()) { st.execute("CREATE TABLE t(id INT PRIMARY KEY)"); }

            Connection c = DriverManager.getConnection(url, "sa", "");
            c.setAutoCommit(false);
            insert(c, 1);
            Savepoint s1 = c.setSavepoint();
            insert(c, 2);
            insert(c, 3);
            c.rollback(s1);
            System.out.println(count(c) + " " + count(other));

            c.setAutoCommit(true);
            System.out.println(count(other));

            c.setAutoCommit(false);
            insert(c, 4);
            try { insert(c, 4); } catch (SQLException e) { System.out.print(e.getSQLState() + " "); }
            System.out.print(count(c) + " ");
            c.close();
            System.out.println(count(other));
        }
    }
}
