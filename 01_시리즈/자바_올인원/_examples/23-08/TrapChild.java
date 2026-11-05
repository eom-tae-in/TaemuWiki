import java.io.*;
import java.math.*;
import java.net.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

/** TrapLab이 H2와 미니 PostgreSQL 드라이버를 클래스 경로에 올려 띄우는 자식 프로그램. */
public class TrapChild {
    static final String PG = "jdbc:minipg://127.0.0.1:54329/postgres", PG_FREEZE = "jdbc:minipg://127.0.0.1:54331/postgres";
    static final ExecutorService POOL = Executors.newCachedThreadPool(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; });

    public static void main(String[] args) throws Exception {
        try (FreezeProxy proxy = new FreezeProxy(54331, 54329)) {
            timeouts(proxy);
            idleInTransaction();
            timeZones();
            numbers();
            textLength();
        }
        POOL.shutdownNow();
    }

    // ── 도우미 ───────────────────────────────────────────────────────
    static Connection pg(String url) throws SQLException { Properties p = new Properties(); p.setProperty("user", "test"); return DriverManager.getConnection(url, p); }
    static Connection h2() throws SQLException { return DriverManager.getConnection("jdbc:h2:mem:trap;DB_CLOSE_DELAY=-1", "sa", ""); }
    static void exec(Connection c, String sql) throws SQLException { try (Statement st = c.createStatement()) { st.execute(sql); } }
    static String one(Connection c, String sql) throws SQLException { try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) { rs.next(); return rs.getString(1); } }
    static long ms(long t) { return (System.nanoTime() - t) / 1_000_000; }
    static long r100(long ms) { return Math.round(ms / 100.0) * 100; }
    static String err(SQLException e) { return e.getSQLState() + " (" + e.getMessage() + ")"; }

    // ① ------------------------------------------------------------------
    static void timeouts(FreezeProxy proxy) throws Exception {
        System.out.println("① 타임아웃 — 기다림에 한도가 없으면");
        try (Connection c = pg(PG)) {
            exec(c, "SET statement_timeout = '300ms'");
            long t = System.nanoTime();
            try { one(c, "SELECT pg_sleep(5)"); } catch (SQLException e) { System.out.printf("  서버 statement_timeout 300ms: pg_sleep(5) → %s, 약 %dms%n", err(e), r100(ms(t))); }
        }
        try (Connection c = pg(PG)) {
            try (Statement st = c.createStatement()) {
                st.setQueryTimeout(1);
                long t = System.nanoTime();
                try { st.executeQuery("SELECT pg_sleep(5)"); } catch (SQLException e) { System.out.printf("  JDBC setQueryTimeout(1): pg_sleep(5) → %s, 약 %dms  ← 드라이버가 취소 요청을 보냄%n", err(e), r100(ms(t))); }
            }
        }
        try (Connection holder = pg(PG); Connection waiter = pg(PG)) {
            exec(holder, "CREATE TABLE stock(id INT PRIMARY KEY, qty INT)");
            exec(holder, "INSERT INTO stock VALUES (1, 10)");
            for (boolean limit : new boolean[] { false, true }) {
                holder.setAutoCommit(false);
                exec(holder, "UPDATE stock SET qty = qty - 1 WHERE id = 1");          // 행 잠금을 쥔 채
                Future<?> release = POOL.submit(() -> { Thread.sleep(1500); holder.commit(); holder.setAutoCommit(true); return null; });
                exec(waiter, limit ? "SET lock_timeout = '300ms'" : "SET lock_timeout = 0");
                long t = System.nanoTime();
                String res;
                try { exec(waiter, "UPDATE stock SET qty = qty - 1 WHERE id = 1"); res = "성공"; } catch (SQLException e) { res = err(e); }
                System.out.printf("  잠긴 행 UPDATE, lock_timeout %s → %s, 약 %dms%n", limit ? "300ms" : "없음 ", res, r100(ms(t)));
                release.get();
            }
        }
        for (int netTimeout : new int[] { 0, 500 }) {
            Connection c = pg(PG_FREEZE);
            if (netTimeout > 0) c.setNetworkTimeout(POOL, netTimeout);
            proxy.frozen = true;                                                      // 서버 응답이 오지 않는 상황(장비 장애·패킷 유실)
            long t = System.nanoTime();
            Future<String> f = POOL.submit(() -> { try { return "응답 " + one(c, "SELECT 1"); } catch (SQLException e) { return err(e); } });
            String res;
            try { res = f.get(3, TimeUnit.SECONDS); }
            catch (TimeoutException e) { res = "3초가 지나도 응답 없음 — 스레드가 계속 기다리는 중"; }
            System.out.printf("  서버 무응답, setNetworkTimeout %s → %s, 약 %dms%n", netTimeout > 0 ? netTimeout + "ms" : "없음 ", res, r100(ms(t)));
            proxy.frozen = false;
            try { f.get(5, TimeUnit.SECONDS); } catch (Exception ignored) { }
            try { c.close(); } catch (SQLException ignored) { }
        }
    }

    // ② ------------------------------------------------------------------
    static void idleInTransaction() throws Exception {
        System.out.println("\n② 'idle in transaction' — 트랜잭션을 열어 둔 채 잊어버린 연결");
        try (Connection admin = pg(PG); Connection forgot = pg(PG); Connection other = pg(PG)) {
            exec(admin, "UPDATE stock SET qty = 10 WHERE id = 1");
            forgot.setAutoCommit(false);
            exec(forgot, "UPDATE stock SET qty = qty - 1 WHERE id = 1");             // 그리고 커밋도 롤백도 안 함(예외 경로에서 놓침)
            Future<Long> blocked = POOL.submit(() -> { long t = System.nanoTime(); exec(other, "UPDATE stock SET qty = qty - 1 WHERE id = 1"); return ms(t); });
            Thread.sleep(400);
            try (Statement st = admin.createStatement(); ResultSet rs = st.executeQuery(
                    "SELECT state, coalesce(wait_event_type, '-'), left(query, 45) FROM pg_stat_activity WHERE backend_type = 'client backend' AND pid <> pg_backend_pid() ORDER BY backend_start")) {
                while (rs.next()) System.out.printf("  pg_stat_activity: 상태 %-20s 기다림 %-5s 마지막 질의 %s%n", rs.getString(1), rs.getString(2), rs.getString(3));
            }
            forgot.rollback();
            System.out.println("  잊었던 연결이 롤백하자 막혀 있던 UPDATE가 " + r100(blocked.get()) + "ms 만에 끝남");
        }
        try (Connection forgot = pg(PG); Connection other = pg(PG)) {
            exec(forgot, "SET idle_in_transaction_session_timeout = '500ms'");
            forgot.setAutoCommit(false);
            exec(forgot, "UPDATE stock SET qty = qty - 1 WHERE id = 1");
            long t = System.nanoTime();
            exec(other, "UPDATE stock SET qty = qty - 1 WHERE id = 1");
            System.out.println("  idle_in_transaction_session_timeout 500ms: 서버가 잊힌 연결을 끊어 다른 UPDATE가 약 " + r100(ms(t)) + "ms 만에 진행");
            try { exec(forgot, "SELECT 1"); } catch (SQLException e) { System.out.println("  잊었던 연결을 다시 쓰면 → " + err(e)); }
        }
    }

    // ③ ------------------------------------------------------------------
    static void timeZones() throws Exception {
        System.out.println("\n③ 시간대 — 같은 순간, 다른 숫자");
        String url = "jdbc:h2:" + java.nio.file.Path.of("work/tzdb").toAbsolutePath();
        try (Connection c = DriverManager.getConnection(url, "sa", "")) {
            exec(c, "CREATE TABLE ev(id INT PRIMARY KEY, ts TIMESTAMP, tstz TIMESTAMP WITH TIME ZONE)");
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO ev VALUES (1, ?, ?)")) {
                ps.setObject(1, LocalDateTime.of(2026, 3, 1, 9, 0));
                ps.setObject(2, OffsetDateTime.of(2026, 3, 1, 9, 0, 0, 0, ZoneOffset.ofHours(9)));
                ps.executeUpdate();
            }
        }
        System.out.println("  H2(파일 DB 하나를 JVM 여러 개가 차례로 사용): TIMESTAMP 열에 2026-03-01T09:00, TIMESTAMP WITH TIME ZONE 열에 2026-03-01T09:00+09:00");
        for (String tz : List.of("Asia/Seoul", "UTC", "America/New_York")) {
            String[] r = probe(tz, "read", url).split("\\|");
            System.out.printf("    JVM 시간대 %-17s getTimestamp(ts).toInstant() = %s | getObject(ts, LocalDateTime) = %s | getObject(tstz, OffsetDateTime).toInstant() = %s%n", tz, r[0], r[1], r[2]);
        }
        System.out.println("  H2: 서버 두 대가 같은 순간 2026-03-01T00:00:00Z를 setTimestamp(Timestamp.from(순간))로 TIMESTAMP 열에 저장");
        probe("UTC", "write", url, "2");
        probe("Asia/Seoul", "write", url, "3");
        try (Connection c = DriverManager.getConnection(url, "sa", ""); Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT id, ts FROM ev WHERE id IN (2, 3) ORDER BY id")) {
            while (rs.next()) System.out.printf("    서버 %s(JVM 시간대 %s) → 열에 저장된 값 %s%n", rs.getInt(1) == 2 ? "A" : "B", rs.getInt(1) == 2 ? "UTC" : "Asia/Seoul", rs.getObject(2, LocalDateTime.class));
        }
        try (Connection c = pg(PG)) {
            System.out.println("  PostgreSQL: 같은 글자 '2026-03-01 09:00:00+09'를 세션 TimeZone별로 (날짜는 '2026-03-01 08:00+09'의 ::date)");
            for (String tz : List.of("Asia/Seoul", "UTC")) {
                exec(c, "SET TimeZone = '" + tz + "'");
                System.out.printf("    TimeZone %-10s ::timestamptz → %s | ::timestamp → %s | 그 순간의 날짜 → %s%n", tz,
                        one(c, "SELECT '2026-03-01 09:00:00+09'::timestamptz"), one(c, "SELECT '2026-03-01 09:00:00+09'::timestamp"), one(c, "SELECT ('2026-03-01 08:00:00+09'::timestamptz)::date"));
            }
        }
    }

    static String probe(String tz, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"), "-Duser.timezone=" + tz, "-cp", System.getProperty("java.class.path"), "TzProbe.java"));
        cmd.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes()).trim();
        if (p.waitFor() != 0) throw new IllegalStateException(out);
        return out;
    }

    // ④ ------------------------------------------------------------------
    static void numbers() throws Exception {
        System.out.println("\n④ 숫자 정밀도");
        double d = 0;
        for (int i = 0; i < 10; i++) d += 0.1;
        System.out.println("  자바 double: 0.1을 10번 더하면 " + d);
        try (Connection c = pg(PG)) {
            System.out.println("  PostgreSQL: 0.1::float8 + 0.2::float8 = " + one(c, "SELECT 0.1::float8 + 0.2::float8") + " | 0.1::numeric + 0.2::numeric = " + one(c, "SELECT 0.1::numeric + 0.2::numeric"));
            exec(c, "CREATE TABLE money(id INT PRIMARY KEY, amt NUMERIC(10,2), small NUMERIC(5,2), r REAL)");
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO money(id, amt) VALUES (1, ?)")) { ps.setBigDecimal(1, new BigDecimal("1.005")); ps.executeUpdate(); }
            System.out.println("  NUMERIC(10,2)에 1.005를 넣으면 저장값 " + one(c, "SELECT amt FROM money WHERE id = 1")
                    + " | 자바 setScale(2, HALF_EVEN) = " + new BigDecimal("1.005").setScale(2, RoundingMode.HALF_EVEN) + ", HALF_UP = " + new BigDecimal("1.005").setScale(2, RoundingMode.HALF_UP));
            System.out.println("  round(2.5::numeric) = " + one(c, "SELECT round(2.5::numeric)") + " | round(2.5::float8) = " + one(c, "SELECT round(2.5::float8)")
                    + " | round(3.5::float8) = " + one(c, "SELECT round(3.5::float8)"));
            try { exec(c, "INSERT INTO money(id, small) VALUES (2, 1234.5)"); } catch (SQLException e) { System.out.println("  NUMERIC(5,2)에 1234.5 → " + err(e)); }
            exec(c, "INSERT INTO money(id, r) VALUES (3, 16777217)");
            System.out.println("  REAL에 16777217 → 저장값 " + one(c, "SELECT r FROM money WHERE id = 3") + " | 같은 값을 자바 float로: " + (float) 16777217);
            BigDecimal fromDb = new BigDecimal(one(c, "SELECT 1.1::numeric(10,2)"));
            System.out.println("  NUMERIC(10,2)에서 읽은 " + fromDb + ": equals(new BigDecimal(\"1.1\")) = " + fromDb.equals(new BigDecimal("1.1")) + ", compareTo = " + fromDb.compareTo(new BigDecimal("1.1")));
        }
        try (Connection c = h2()) {
            exec(c, "CREATE TABLE big(n BIGINT)");
            exec(c, "INSERT INTO big VALUES (3000000000)");
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT n FROM big")) {
                rs.next();
                System.out.print("  H2: BIGINT 3000000000을 getLong → " + rs.getLong(1) + " | getInt → ");
                try { System.out.println(rs.getInt(1)); } catch (SQLException e) { System.out.println(e.getClass().getSimpleName() + " " + e.getSQLState() + " (" + e.getMessage().split(":")[0] + ")"); }
            }
        }
    }

    // ⑤ ------------------------------------------------------------------
    static void textLength() throws Exception {
        System.out.println("\n⑤ 글자 수 — VARCHAR(5)");
        String[] inputs = { "가나다라마", "가나다라마바", "😀😀😀😀😀" };
        for (String db : List.of("PostgreSQL", "H2")) {
            try (Connection c = db.equals("H2") ? h2() : pg(PG)) {
                exec(c, "CREATE TABLE nick(name VARCHAR(5))");
                for (String s : inputs) {
                    String res;
                    try (PreparedStatement ps = c.prepareStatement("INSERT INTO nick VALUES (?)")) { ps.setString(1, s); ps.executeUpdate(); res = "저장됨"; }
                    catch (SQLException e) { res = "오류 " + e.getSQLState(); }
                    System.out.printf("  %-10s %-8s 자바 length() %2d, codePointCount %d, UTF-8 %2d바이트 → %s%n", db, s, s.length(), s.codePointCount(0, s.length()), s.getBytes(java.nio.charset.StandardCharsets.UTF_8).length, res);
                }
            }
        }
    }

    // ── 응답을 멈출 수 있는 중계기: frozen이면 서버 → 클라이언트 바이트를 붙잡아 둬요 ─────────────
    static final class FreezeProxy implements AutoCloseable {
        final ServerSocket server;
        volatile boolean frozen;

        FreezeProxy(int listen, int target) throws IOException {
            server = new ServerSocket(listen, 50, InetAddress.getLoopbackAddress());
            POOL.submit(() -> {
                while (!server.isClosed()) {
                    Socket client = server.accept(), upstream = new Socket(InetAddress.getLoopbackAddress(), target);
                    pipe(client, upstream, false);
                    pipe(upstream, client, true);
                }
                return null;
            });
        }

        void pipe(Socket from, Socket to, boolean freezable) {
            POOL.submit(() -> {
                byte[] buf = new byte[64 * 1024];
                try (InputStream in = from.getInputStream(); OutputStream out = to.getOutputStream()) {
                    for (int n; (n = in.read(buf)) > 0; ) {
                        while (freezable && frozen) Thread.sleep(5);
                        out.write(buf, 0, n);
                        out.flush();
                    }
                } catch (IOException ignored) { }
                try { from.close(); to.close(); } catch (IOException ignored) { }
                return null;
            });
        }

        @Override public void close() throws IOException { server.close(); }
    }
}
