import java.sql.*;
import java.time.*;

/** TrapChild가 JVM 기본 시간대(-Duser.timezone)를 바꿔 가며 띄우는 작은 프로그램. 서버 여러 대가 같은 DB를 쓰는 상황을 흉내 내요. */
public class TzProbe {
    public static void main(String[] args) throws Exception {
        try (Connection c = DriverManager.getConnection(args[1], "sa", "")) {
            if (args[0].equals("write")) {
                try (PreparedStatement ps = c.prepareStatement("INSERT INTO ev(id, ts) VALUES (?, ?)")) {
                    ps.setInt(1, Integer.parseInt(args[2]));
                    ps.setTimestamp(2, Timestamp.from(Instant.parse("2026-03-01T00:00:00Z")));   // 같은 순간을 옛 API로
                    ps.executeUpdate();
                }
                return;
            }
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT ts, ts, tstz FROM ev WHERE id = 1")) {
                rs.next();
                System.out.printf("%s|%s|%s%n", rs.getTimestamp(1).toInstant(), rs.getObject(2, LocalDateTime.class), rs.getObject(3, OffsetDateTime.class).toInstant());
            }
        }
    }
}
