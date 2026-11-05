import java.sql.*;
import java.util.*;

public class Quiz {
    static int queries = 0;
    static final Map<Long, String[]> cache = new HashMap<>();      // 아주 작은 영속성 컨텍스트: id → 엔티티(이름 한 칸짜리 배열)
    static final Map<Long, String> snapshot = new HashMap<>();     // 불러온 순간의 이름

    static String[] find(Connection c, long id) throws SQLException {
        String[] hit = cache.get(id);
        if (hit != null) return hit;
        queries++;
        try (PreparedStatement ps = c.prepareStatement("SELECT name FROM team WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                String[] e = { rs.getString(1) };
                cache.put(id, e);
                snapshot.put(id, e[0]);
                return e;
            }
        }
    }

    static int flush(Connection c) throws SQLException {
        int updates = 0;
        for (Map.Entry<Long, String[]> en : cache.entrySet()) {
            String now = en.getValue()[0];
            if (Objects.equals(now, snapshot.get(en.getKey()))) continue;
            try (PreparedStatement ps = c.prepareStatement("UPDATE team SET name = ? WHERE id = ?")) { ps.setString(1, now); ps.setLong(2, en.getKey()); ps.executeUpdate(); }
            snapshot.put(en.getKey(), now);
            updates++;
        }
        return updates;
    }

    public static void main(String[] args) throws Exception {
        String url = "jdbc:h2:mem:q;DB_CLOSE_DELAY=-1";
        try (Connection c = DriverManager.getConnection(url, "sa", ""); Connection other = DriverManager.getConnection(url, "sa", "")) {
            try (Statement st = c.createStatement()) { st.execute("CREATE TABLE team(id BIGINT PRIMARY KEY, name VARCHAR(20))"); st.execute("INSERT INTO team VALUES (1, 'A'), (2, 'B')"); }

            String[] a = find(c, 1), b = find(c, 1);
            a[0] = "A2";
            System.out.println(queries + " " + b[0]);

            try (Statement st = other.createStatement()) { st.executeUpdate("UPDATE team SET name = 'X' WHERE id = 1"); }
            System.out.println(find(c, 1)[0] + " " + queries);

            System.out.println(flush(c) + " " + flush(c));
            try (Statement st = other.createStatement(); ResultSet rs = st.executeQuery("SELECT name FROM team WHERE id = 1")) { rs.next(); System.out.println(rs.getString(1)); }

            cache.clear();
            snapshot.clear();
            for (long id : new long[] { 1, 2, 1, 2 }) find(c, id);
            System.out.println(queries);
        }
    }
}
