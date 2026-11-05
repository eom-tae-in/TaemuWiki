import java.sql.*;
import java.time.*;

/**
 * DB에 시각을 넣고, 시간대가 다른 서버가 읽으면 (H2 파일 DB)
 * 실행: java -Duser.timezone=Asia/Seoul -cp "out:lib/*" Jdbc write
 *       java -Duser.timezone=UTC        -cp "out:lib/*" Jdbc read
 */
public class Jdbc {
    static final String URL = "jdbc:h2:./orders-db";

    public static void main(String[] args) throws Exception {
        Instant orderedAt = Instant.parse("2026-10-23T07:30:00Z");      // 서울 16:30에 들어온 주문
        try (Connection c = DriverManager.getConnection(URL)) {
            if (args[0].equals("write")) {
                c.createStatement().execute("DROP TABLE IF EXISTS orders");
                c.createStatement().execute("CREATE TABLE orders (ts TIMESTAMP, ldt TIMESTAMP, tstz TIMESTAMP WITH TIME ZONE)");
                try (PreparedStatement ps = c.prepareStatement("INSERT INTO orders VALUES (?, ?, ?)")) {
                    ps.setTimestamp(1, Timestamp.from(orderedAt));                               // ❌ 레거시: 기본 시간대의 벽시계로 바꿔 저장
                    ps.setObject(2, LocalDateTime.ofInstant(orderedAt, ZoneId.systemDefault()));  // ❌ 벽시계만 (기준 시간대가 사라짐)
                    ps.setObject(3, orderedAt.atOffset(ZoneOffset.UTC));                         // ✅ 순간 + 오프셋
                    ps.executeUpdate();
                }
            }
            try (ResultSet rs = c.createStatement().executeQuery(
                    "SELECT ts, ldt, tstz, CAST(ts AS VARCHAR) raw_ts, CAST(tstz AS VARCHAR) raw_tstz FROM orders")) {
                rs.next();
                System.out.println(args[0] + " (JVM 기본 시간대 " + ZoneId.systemDefault() + ")");
                System.out.println("   DB에 저장된 값: ts = " + rs.getString("raw_ts") + ", tstz = " + rs.getString("raw_tstz"));
                System.out.println("   getTimestamp(ts).toInstant()    = " + rs.getTimestamp("ts").toInstant());
                System.out.println("   getObject(ldt, LocalDateTime)   = " + rs.getObject("ldt", LocalDateTime.class) + "  (어느 시간대의 16:30?)");
                System.out.println("   getObject(tstz, OffsetDateTime) = " + rs.getObject("tstz", OffsetDateTime.class).toInstant());
            }
        }
    }
}
