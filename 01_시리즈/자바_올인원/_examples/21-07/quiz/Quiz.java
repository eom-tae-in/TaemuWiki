import java.sql.*;

// 실행: java -cp h2-2.2.220.jar Quiz.java
public class Quiz {
    static String count(String url) {
        try (Connection c = DriverManager.getConnection(url); Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM t")) {
            rs.next();
            return String.valueOf(rs.getInt(1));
        } catch (SQLException e) {
            return "오류 " + e.getErrorCode();
        }
    }

    public static void main(String[] args) throws Exception {
        for (String url : new String[] { "jdbc:h2:mem:a", "jdbc:h2:mem:b;DB_CLOSE_DELAY=-1" }) {
            try (Connection c = DriverManager.getConnection(url); Statement s = c.createStatement()) {
                s.execute("CREATE TABLE t(id INT)");
                s.execute("INSERT INTO t VALUES (1), (2)");
                System.out.print(count(url) + " ");                      // 첫 연결이 열려 있는 동안
            }
            System.out.println(count(url));                              // 모든 연결을 닫은 뒤
        }
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:b;DB_CLOSE_DELAY=-1")) {
            c.setAutoCommit(false);
            c.createStatement().execute("INSERT INTO t VALUES (3)");
            System.out.print(count("jdbc:h2:mem:b;DB_CLOSE_DELAY=-1") + " ");   // 다른 연결에서 본 커밋 전 값
            c.rollback();
        }
        System.out.println(count("jdbc:h2:mem:b;DB_CLOSE_DELAY=-1"));
    }
}
