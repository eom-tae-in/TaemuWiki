import java.sql.*;
import java.util.*;
import javax.sql.DataSource;

/** JdbcArchLab이 클래스 경로에 H2와 미니 드라이버를 올려 띄우는 자식 프로그램. */
public class ArchChild {
    static final String PG = "jdbc:minipg://127.0.0.1:54329/postgres";

    public static void main(String[] args) throws Exception {
        System.out.println("① DriverManager가 찾은 드라이버 (Class.forName 없이 — ServiceLoader가 META-INF/services/java.sql.Driver를 읽어요)");
        for (Driver d : Collections.list(DriverManager.getDrivers())) System.out.println("  " + d.getClass().getName() + " " + d.getMajorVersion() + "." + d.getMinorVersion() + " jdbcCompliant=" + d.jdbcCompliant());

        System.out.println("\n② URL이 드라이버를 고르는 법 — 차례로 물어서 null이 아닌 첫 응답");
        Properties p = new Properties();
        p.setProperty("user", "test");
        for (String url : List.of("jdbc:h2:mem:shop", PG, "jdbc:mysql://127.0.0.1:3306/shop")) {
            try (Connection c = DriverManager.getConnection(url, p)) {
                System.out.println("  " + url + " → " + (c.getClass().getName().startsWith("jdk.proxy") || c.getClass().getName().contains("$Proxy") ? c.toString() + " (" + c.getClass().getSimpleName().replaceAll("\\d+", "N") + ")" : c.getClass().getName()));
            } catch (SQLException e) {
                System.out.println("  " + url + " → SQLException(SQLState " + e.getSQLState() + "): " + e.getMessage());
            }
        }

        System.out.println("\n③ 드라이버가 하는 일 = DB의 통신 규약 구현 — 미니 드라이버의 PostgreSQL 프로토콜 기록");
        Properties tp = new Properties();
        tp.setProperty("user", "test");
        tp.setProperty("trace", "true");
        try (Connection c = DriverManager.getConnection(PG, tp)) {
            mini.PgWire w = c.unwrap(mini.PgWire.class);
            List<String> start = new ArrayList<>(w.trace);
            int ps = 0;
            for (String s : start) {
                if (s.contains("ParameterStatus")) { ps++; if (ps > 2) continue; }
                System.out.println("  " + s);
            }
            System.out.println("  … ParameterStatus 모두 " + ps + "개 (server_version=" + w.params.get("server_version").split(" ")[0] + ", TimeZone=" + w.params.get("TimeZone") + ", client_encoding=" + w.params.get("client_encoding") + ")");
            w.trace.clear();
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT 1 AS one, '자바' AS lang, NULL AS nothing")) {
                w.trace.forEach(s -> System.out.println("  " + s));
                rs.next();
                System.out.println("  ResultSet: one=" + rs.getInt("one") + ", lang=" + rs.getString("lang") + ", nothing=" + rs.getString("nothing") + " (wasNull=" + rs.wasNull() + ")");
            }
            w.trace.clear();
            try (Statement st = c.createStatement()) { st.executeQuery("SELECT * FROM no_such_table"); }
            catch (SQLException e) { System.out.println("  없는 테이블 → SQLException SQLState=" + e.getSQLState() + " \"" + e.getMessage() + "\""); }
            try { c.getMetaData(); } catch (SQLFeatureNotSupportedException e) { System.out.println("  미니 드라이버의 getMetaData() → " + e.getClass().getSimpleName()); }
        }

        System.out.println("\n④ 연결 하나를 여는 비용 (20번 열고 닫기, 평균)");
        for (String url : List.of("jdbc:h2:mem:x", PG)) {
            for (int i = 0; i < 3; i++) DriverManager.getConnection(url, p).close();       // 데우기
            Set<String> pids = new HashSet<>();
            long t0 = System.nanoTime();
            for (int i = 0; i < 20; i++) {
                try (Connection c = DriverManager.getConnection(url, p)) {
                    if (url.startsWith("jdbc:minipg")) try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT pg_backend_pid()")) { rs.next(); pids.add(rs.getString(1)); }
                }
            }
            double ms = (System.nanoTime() - t0) / 1e6 / 20;
            System.out.printf("  %-38s 평균 %6.2f ms%s%n", url, ms, pids.isEmpty() ? "  (같은 프로세스 안의 메모리 DB)" : "  서버 프로세스 pid가 " + pids.size() + "개 — 연결마다 새 백엔드 프로세스");
        }

        System.out.println("\n⑤ DataSource와 DatabaseMetaData (H2)");
        org.h2.jdbcx.JdbcDataSource ds = new org.h2.jdbcx.JdbcDataSource();
        ds.setURL("jdbc:h2:mem:shop;DB_CLOSE_DELAY=-1");
        ds.setUser("sa");
        DataSource asDs = ds;
        try (Connection c = asDs.getConnection()) {
            DatabaseMetaData md = c.getMetaData();
            System.out.println("  " + md.getDatabaseProductName() + " " + md.getDatabaseProductVersion() + " / 드라이버 " + md.getDriverName() + " " + md.getDriverVersion() + " / JDBC " + md.getJDBCMajorVersion() + "." + md.getJDBCMinorVersion());
            String[] names = { "", "READ_UNCOMMITTED", "READ_COMMITTED", "", "REPEATABLE_READ", "", "", "", "SERIALIZABLE" };
            List<String> sup = new ArrayList<>();
            for (int lv : new int[] { 1, 2, 4, 8 }) if (md.supportsTransactionIsolationLevel(lv)) sup.add(names[lv]);
            System.out.println("  기본 격리 수준 " + names[md.getDefaultTransactionIsolation()] + ", 지원 " + sup + ", 배치 " + md.supportsBatchUpdates() + ", 자동 생성 키 " + md.supportsGetGeneratedKeys());
            System.out.println("  Connection 구현 클래스 " + c.getClass().getName() + ", autoCommit 기본값 " + c.getAutoCommit());
        }
    }
}
