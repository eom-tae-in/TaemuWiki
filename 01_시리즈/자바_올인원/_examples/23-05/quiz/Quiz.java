import java.sql.*;
import java.util.*;

public class Quiz {
    static final String URL = "jdbc:h2:mem:q;DB_CLOSE_DELAY=-1";
    static final Deque<Connection> idle = new ArrayDeque<>();      // 아주 작은 풀: 프록시 없이 진짜 연결을 그대로 빌려줘요

    static Connection borrow() throws SQLException {
        Connection c = idle.pollFirst();
        return c != null ? c : DriverManager.getConnection(URL, "sa", "");
    }

    static void giveBack(Connection c) { idle.offerFirst(c); }

    static void insert(Connection c, int id) throws SQLException {
        try (Statement st = c.createStatement()) { st.executeUpdate("INSERT INTO t VALUES (" + id + ")"); }
    }

    static int count(Connection c) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT count(*) FROM t")) { rs.next(); return rs.getInt(1); }
    }

    public static void main(String[] args) throws Exception {
        try (Connection other = DriverManager.getConnection(URL, "sa", "")) {
            try (Statement st = other.createStatement()) { st.execute("CREATE TABLE t(id INT PRIMARY KEY)"); }

            Connection a = borrow();
            a.setAutoCommit(false);
            insert(a, 1);
            giveBack(a);                                        // 커밋을 잊고 반납

            Connection b = borrow();
            System.out.println((a == b) + " " + b.getAutoCommit());
            insert(b, 2);
            giveBack(b);
            System.out.println(count(other));

            Connection c = borrow();
            c.rollback();
            c.setAutoCommit(true);
            giveBack(c);

            Connection d = borrow();
            Connection e = borrow();
            System.out.println((d == a) + " " + (e == a) + " " + idle.size());

            a.close();                                          // 예전 코드가 뒤늦게 '자기 연결'을 닫음
            System.out.println(d.isClosed() + " " + e.isClosed());

            insert(e, 3);
            System.out.println(count(other));
            e.close();
        }
    }
}
