import java.sql.*;
import java.util.*;

/** 값을 글자로 이어 붙일 때와 파라미터로 넘길 때, DB가 받는 문장이 어떻게 다른지 봐요. 내 컴퓨터의 실습 DB에만 쓰세요. */
public class Binding {
    static final Set<String> SORTABLE = Set.of("bike_id", "status");

    static int count(ResultSet rs) throws SQLException { int n = 0; while (rs.next()) n++; return n; }

    public static void main(String[] args) throws Exception {
        String url = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab");
        try (Connection c = DriverManager.getConnection(url, "postgres", System.getenv().getOrDefault("DB_PASSWORD", "lab"));
             Statement s = c.createStatement()) {
            s.execute("create temp table bike (tenant_id text, bike_id text, status text)");
            s.execute("insert into bike values ('A','B17','AVAILABLE'), ('A','B18','AVAILABLE'), ('B','B17','AVAILABLE')");

            for (String input : List.of("B17", "x' or '1'='1")) {
                String sql = "select * from bike where tenant_id = 'A' and bike_id = '" + input + "'";
                System.out.println("입력: " + input);
                System.out.println("  이어 붙인 문장: " + sql);
                System.out.println("  이어 붙이면   : " + count(s.executeQuery(sql)) + "행");
                // region bind
                try (PreparedStatement p = c.prepareStatement("select * from bike where tenant_id = ? and bike_id = ?")) {
                    p.setString(1, "A");
                    p.setString(2, input);
                    System.out.println("  파라미터로    : " + count(p.executeQuery()) + "행");
                }
                // endregion
            }

            String sort = "status; drop table bike";
            System.out.println("정렬 기준은 파라미터로 못 넘겨요. 허용 목록에 있나? " + SORTABLE.contains(sort));
        }
    }
}
