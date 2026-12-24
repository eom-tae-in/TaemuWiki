import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** 23-05 ⑧~⑭ 진짜 HikariCP 7로 MiniPool의 실험을 다시: mvn -q compile exec:exec */
public class HikariLab {
    public static void main(String[] args) throws Exception {
        try (PgDocker pg = PgDocker.start()) {
            defaults();
            cost();
            exhaustion();
            leak();
            reset();
            killed();
            limits();
        }
    }

    static HikariConfig config(String name, int max) {
        HikariConfig c = new HikariConfig();
        c.setPoolName(name);
        c.setJdbcUrl(PgDocker.URL);
        c.setUsername(PgDocker.USER);
        c.setPassword(PgDocker.PASSWORD);
        c.setMaximumPoolSize(max);
        return c;
    }

    // ⑧ ------------------------------------------------------------------
    static void defaults() {
        System.out.println("⑧ 아무것도 안 정했을 때의 값 — 풀을 만든 뒤 HikariCP에게 직접 물어봄");
        HikariConfig c = new HikariConfig();
        c.setJdbcUrl(PgDocker.URL);
        c.setUsername(PgDocker.USER);
        c.setPassword(PgDocker.PASSWORD);
        try (HikariDataSource ds = new HikariDataSource(c)) {
            System.out.println("  maximumPoolSize " + ds.getMaximumPoolSize() + ", minimumIdle " + ds.getMinimumIdle() + ", connectionTimeout " + ds.getConnectionTimeout() / 1000 + "초, validationTimeout " + ds.getValidationTimeout() / 1000
                    + "초, idleTimeout " + ds.getIdleTimeout() / 60000 + "분, maxLifetime " + ds.getMaxLifetime() / 60000 + "분, keepaliveTime " + ds.getKeepaliveTime() / 60000 + "분, leakDetectionThreshold " + ds.getLeakDetectionThreshold());
        }
    }

    // ⑨ ------------------------------------------------------------------
    static void cost() throws Exception {
        System.out.println("\n⑨ 연결 하나의 값 — 'SELECT 1' 200번의 평균 (도커의 PostgreSQL 16, SCRAM 암호 인증)");
        for (int i = 0; i < 30; i++) try (Connection c = PgDocker.connect()) { one(c, "SELECT 1"); }
        long t = System.nanoTime();
        for (int i = 0; i < 200; i++) try (Connection c = PgDocker.connect()) { one(c, "SELECT 1"); }
        double fresh = (System.nanoTime() - t) / 200 / 1e6;
        try (HikariDataSource ds = new HikariDataSource(config("cost", 2))) {
            for (int i = 0; i < 500; i++) try (Connection c = ds.getConnection()) { one(c, "SELECT 1"); }
            t = System.nanoTime();
            for (int i = 0; i < 200; i++) try (Connection c = ds.getConnection()) { one(c, "SELECT 1"); }
            double pooled = (System.nanoTime() - t) / 200 / 1e6;
            t = System.nanoTime();
            for (int i = 0; i < 100_000; i++) try (Connection c = ds.getConnection()) { }
            System.out.printf("  매번 새 연결 %.2f ms | 풀에서 %.3f ms | 질의 없이 빌리고 반납만 %.0f ns%n", fresh, pooled, (System.nanoTime() - t) / 100_000.0);
            try (Connection c = ds.getConnection()) { System.out.println("  풀이 준 연결의 진짜 클래스 → " + c.getClass().getName() + ", 속의 연결 → " + c.unwrap(org.postgresql.PGConnection.class).getClass().getName()); }
        }
    }

    // ⑩ ------------------------------------------------------------------
    static void exhaustion() throws Exception {
        System.out.println("\n⑩ 풀 고갈 — 최대 2개, connectionTimeout 300ms, 둘이 연결을 쥔 채 800ms 외부 API를 기다림");
        HikariConfig cfg = config("small", 2);
        cfg.setConnectionTimeout(300);
        try (HikariDataSource ds = new HikariDataSource(cfg)) {
            List<Thread> hold = new ArrayList<>();
            for (int i = 0; i < 2; i++) hold.add(Thread.ofVirtual().start(() -> { try (Connection c = ds.getConnection()) { one(c, "SELECT 1"); Thread.sleep(800); } catch (Exception e) { } }));
            Thread.sleep(150);
            try (Connection c = ds.getConnection()) { System.out.println("  세 번째 요청 성공?!"); } catch (SQLException e) { System.out.println("  세 번째 요청 → " + name(e) + ": " + e.getMessage()); }
            for (Thread t : hold) t.join();
            try (Connection c = ds.getConnection()) { System.out.println("  앞의 요청들이 반납한 뒤 → 성공, 풀 상태 전체 " + ds.getHikariPoolMXBean().getTotalConnections() + ", 사용 중 " + ds.getHikariPoolMXBean().getActiveConnections()); }
        }
    }

    // ⑪ ------------------------------------------------------------------
    static void leak() throws Exception {
        System.out.println("\n⑪ 누수 감지 — leakDetectionThreshold 2초(허용되는 최솟값), close()를 잊은 메서드");
        HikariConfig cfg = config("leaky", 2);
        cfg.setLeakDetectionThreshold(2000);
        try (HikariDataSource ds = new HikariDataSource(cfg)) {
            Connection lost = forgetToClose(ds);
            Thread.sleep(2300);
            System.out.println("  경고 뒤에도 풀 상태 → 사용 중 " + ds.getHikariPoolMXBean().getActiveConnections() + " (되찾아 주지 않아요)");
            lost.close();
        }
    }

    static Connection forgetToClose(HikariDataSource ds) throws SQLException {
        Connection c = ds.getConnection();
        one(c, "SELECT 1");
        return c;
    }

    // ⑫ ------------------------------------------------------------------
    static void reset() throws Exception {
        System.out.println("\n⑫ 반납 때 되돌리기 — 연결 1개짜리 풀, 사용자1이 이것저것 바꾸고 커밋을 잊은 채 반납");
        try (Connection c = PgDocker.connect()) { exec(c, "CREATE TABLE orders (who text)"); }
        try (HikariDataSource ds = new HikariDataSource(config("reset", 1))) {
            Connection first = ds.getConnection();
            int pid = Integer.parseInt(one(first, "SELECT pg_backend_pid()"));
            Statement open = first.createStatement();
            first.setAutoCommit(false);
            first.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
            first.setReadOnly(false);
            exec(first, "INSERT INTO orders VALUES ('사용자1')");
            first.commit();
            exec(first, "SET search_path = pg_catalog");
            exec(first, "SET statement_timeout = '7s'");
            first.commit();
            exec(first, "INSERT INTO public.orders VALUES ('사용자1-커밋 안 함')");
            first.close();
            System.out.println("  반납한 뒤 사용자1이 열어 둔 Statement가 닫혔나? " + open.isClosed());
            try { first.createStatement(); } catch (SQLException e) { System.out.println("  반납한 연결을 다시 쓰면 → " + name(e) + ": " + e.getMessage()); }
            try (Connection second = ds.getConnection()) {
                System.out.println("  사용자2가 받은 연결: 같은 서버 프로세스? " + (Integer.parseInt(one(second, "SELECT pg_backend_pid()")) == pid) + ", autoCommit=" + second.getAutoCommit()
                        + ", 격리 수준 " + (second.getTransactionIsolation() == Connection.TRANSACTION_READ_COMMITTED ? "READ COMMITTED" : "그대로 남음") + ", 주문 " + one(second, "SELECT string_agg(who, ',') FROM public.orders"));
                System.out.println("  그런데 SQL로 바꾼 설정은? search_path=" + one(second, "SHOW search_path") + ", statement_timeout=" + one(second, "SHOW statement_timeout"));
            }
        }
    }

    // ⑬ ------------------------------------------------------------------
    static void killed() throws Exception {
        System.out.println("\n⑬ 쉬고 있는 연결을 서버가 끊으면 (pg_terminate_backend)");
        for (int wait : new int[] {0, 700}) {
            try (HikariDataSource ds = new HikariDataSource(config("killed" + wait, 1))) {
                String pid;
                try (Connection c = ds.getConnection()) { pid = one(c, "SELECT pg_backend_pid()"); }
                if (wait > 0) Thread.sleep(wait);
                else try (Connection c = ds.getConnection()) { one(c, "SELECT 1"); }
                try (Connection admin = PgDocker.connect()) { one(admin, "SELECT pg_terminate_backend(" + pid + ")"); }
                Thread.sleep(50);
                for (int i = 1; i <= 2; i++) {
                    try (Connection c = ds.getConnection()) {
                        System.out.println("  마지막 사용 뒤 " + (wait == 0 ? "0.5초 안" : "0.7초") + ", " + i + "번째 요청 → 성공, 새 서버 프로세스? " + !one(c, "SELECT pg_backend_pid()").equals(pid));
                    } catch (SQLException e) {
                        System.out.println("  마지막 사용 뒤 " + (wait == 0 ? "0.5초 안" : "0.7초") + ", " + i + "번째 요청 → " + name(e) + " " + e.getSQLState() + ": " + e.getMessage());
                    }
                }
            }
        }
    }

    // ⑭ ------------------------------------------------------------------
    static void limits() {
        System.out.println("\n⑭ 말이 안 되는 설정을 주면");
        HikariConfig cfg = config("limits", 2);
        cfg.setMaxLifetime(10_000);
        cfg.setLeakDetectionThreshold(500);
        cfg.setIdleTimeout(5_000);
        cfg.setKeepaliveTime(1_000);
        try (HikariDataSource ds = new HikariDataSource(cfg)) {
            System.out.println("  실제로 쓰인 값 → maxLifetime " + ds.getMaxLifetime() / 1000 + "초, leakDetectionThreshold " + ds.getLeakDetectionThreshold() + ", idleTimeout " + ds.getIdleTimeout() / 1000 + "초, keepaliveTime " + ds.getKeepaliveTime());
        }
        try { config("x", 2).setConnectionTimeout(100); } catch (IllegalArgumentException e) { System.out.println("  connectionTimeout 100ms → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
    }

    static String name(Throwable e) { return e.getClass().getSimpleName(); }

    static String one(Connection c, String sql) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) { rs.next(); return rs.getString(1); }
    }

    static void exec(Connection c, String sql) throws SQLException { try (Statement st = c.createStatement()) { st.execute(sql); } }
}
