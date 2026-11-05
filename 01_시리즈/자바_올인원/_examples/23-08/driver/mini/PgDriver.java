package mini;

import java.lang.reflect.*;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import java.util.logging.Logger;

/**
 * jdbc:minipg://호스트:포트/데이터베이스 를 받아들이는 실습용 JDBC 드라이버.
 * Connection·Statement·PreparedStatement·ResultSet은 동적 프록시(19-05)로 필요한 메서드만 구현하고, 나머지는 SQLFeatureNotSupportedException.
 */
public final class PgDriver implements Driver {
    static { try { DriverManager.registerDriver(new PgDriver()); } catch (SQLException e) { throw new ExceptionInInitializerError(e); } }

    @Override public boolean acceptsURL(String url) { return url != null && url.startsWith("jdbc:minipg://"); }

    @Override
    public Connection connect(String url, Properties info) throws SQLException {
        if (!acceptsURL(url)) return null;                      // 내 URL이 아니면 null — DriverManager가 다음 드라이버에게 물어요
        String rest = url.substring("jdbc:minipg://".length());
        String hostPort = rest.substring(0, rest.indexOf('/')), db = rest.substring(rest.indexOf('/') + 1);
        String host = hostPort.split(":")[0];
        int port = Integer.parseInt(hostPort.split(":")[1]);
        String user = info.getProperty("user", "test");
        try {
            PgWire w = new PgWire(host, port, user, db, Boolean.parseBoolean(info.getProperty("trace", "false")));
            w.setSoTimeout(Integer.parseInt(info.getProperty("socketTimeout", "0")));     // pgjdbc의 socketTimeout처럼(여기선 ms)
            return connection(w);
        } catch (java.io.IOException e) {
            throw new SQLException("연결 실패: " + e.getMessage(), "08001", e);
        }
    }

    // ── Connection ────────────────────────────────────────────────
    static final class ConnState { boolean autoCommit = true, closed; int isolation = Connection.TRANSACTION_READ_COMMITTED; }

    static Connection connection(PgWire w) {
        ConnState st = new ConnState();
        return proxy(Connection.class, (p, m, a) -> switch (m.getName()) {
            case "createStatement" -> statement(w, st, null);
            case "prepareStatement" -> statement(w, st, (String) a[0]);
            case "setAutoCommit" -> {
                boolean on = (Boolean) a[0];
                if (on && !st.autoCommit) run(w, "COMMIT");
                if (!on && st.autoCommit) run(w, "BEGIN ISOLATION LEVEL " + level(st.isolation));
                st.autoCommit = on;
                yield null;
            }
            case "getAutoCommit" -> st.autoCommit;
            case "commit", "rollback" -> {
                run(w, m.getName().toUpperCase());
                if (!st.autoCommit) run(w, "BEGIN ISOLATION LEVEL " + level(st.isolation));
                yield null;
            }
            case "setTransactionIsolation" -> { st.isolation = (Integer) a[0]; yield null; }
            case "getTransactionIsolation" -> st.isolation;
            case "close" -> { if (!st.closed) { st.closed = true; w.close(); } yield null; }
            case "isClosed" -> st.closed;
            case "setNetworkTimeout" -> { w.setSoTimeout((Integer) a[1]); yield null; }      // JDBC 4.1: 응답 없는 서버를 기다리는 한도
            case "isValid" -> { try { run(w, ""); yield true; } catch (Exception e) { yield false; } }   // pgjdbc처럼 빈 질의 한 번
            case "unwrap" -> w;                                  // 실습용: 프로토콜 기록을 보려고 PgWire를 꺼내 줘요
            case "toString" -> "MiniPgConnection[pid=" + w.backendPid + "]";
            case "hashCode" -> System.identityHashCode(p);
            case "equals" -> p == a[0];
            default -> throw new SQLFeatureNotSupportedException("미니 드라이버는 " + m.getName() + "을 지원하지 않아요");
        });
    }

    static String level(int iso) {
        return switch (iso) {
            case Connection.TRANSACTION_READ_UNCOMMITTED -> "READ UNCOMMITTED";
            case Connection.TRANSACTION_REPEATABLE_READ -> "REPEATABLE READ";
            case Connection.TRANSACTION_SERIALIZABLE -> "SERIALIZABLE";
            default -> "READ COMMITTED";
        };
    }

    static PgWire.Result run(PgWire w, String sql) throws Exception { return w.simpleQuery(sql); }

    // ── Statement / PreparedStatement ─────────────────────────────
    static Object statement(PgWire w, ConnState st, String preparedSql) {
        Class<?> type = preparedSql == null ? Statement.class : PreparedStatement.class;
        Map<Integer, String> params = new TreeMap<>();
        List<Map<Integer, String>> batch = new ArrayList<>();
        int[] fetch = { 0 }, timeoutSec = { 0 };
        Object[] last = new Object[1];
        return proxy(type, (p, m, a) -> switch (m.getName()) {
            case "executeQuery" -> {
                String sql = preparedSql == null ? (String) a[0] : preparedSql;
                if (fetch[0] > 0 && !st.autoCommit) {                       // 트랜잭션 안에서만 포털을 조금씩 읽어요(pgjdbc와 같은 규칙)
                    PgWire.Result first = w.openCursor(dollar(sql), values(sql, params), fetch[0]);
                    last[0] = resultSet(first, w, fetch[0]);
                } else {
                    last[0] = resultSet(timed(w, timeoutSec[0], () -> exec(w, preparedSql, a, params)), null, 0);   // 전부 받아 메모리에
                }
                yield last[0];
            }
            case "executeUpdate" -> count(timed(w, timeoutSec[0], () -> exec(w, preparedSql, a, params)).tag());
            case "execute" -> { PgWire.Result r = timed(w, timeoutSec[0], () -> exec(w, preparedSql, a, params)); last[0] = r.columns().isEmpty() ? null : resultSet(r, null, 0); yield last[0] != null; }
            case "getResultSet" -> last[0];
            case "setString", "setInt", "setLong", "setBigDecimal", "setObject" -> { params.put((Integer) a[0], a[1] == null ? null : a[1].toString()); yield null; }
            case "setNull" -> { params.put((Integer) a[0], null); yield null; }
            case "clearParameters" -> { params.clear(); yield null; }
            case "setFetchSize" -> { fetch[0] = (Integer) a[0]; yield null; }
            case "setQueryTimeout" -> { timeoutSec[0] = (Integer) a[0]; yield null; }
            case "cancel" -> { w.cancel(); yield null; }
            case "getFetchSize" -> fetch[0];
            case "addBatch" -> {
                if (preparedSql == null) throw new SQLFeatureNotSupportedException("미니 드라이버는 PreparedStatement 배치만 지원해요");
                batch.add(new TreeMap<>(params));                           // 지금 값들을 한 묶음으로 복사
                yield null;
            }
            case "clearBatch" -> { batch.clear(); yield null; }
            case "executeBatch" -> {
                List<List<String>> rows = new ArrayList<>();
                for (Map<Integer, String> b : batch) rows.add(values(preparedSql, b));
                batch.clear();
                PgWire.BatchResult r = w.pipeline(dollar(preparedSql), rows);
                int[] counts = r.tags().stream().mapToInt(PgDriver::count).toArray();
                if (r.error() != null) throw new BatchUpdateException(r.error().getMessage(), r.error().getSQLState(), 0, counts, r.error());
                yield counts;
            }
            case "close" -> null;
            case "toString" -> type.getSimpleName() + "(" + preparedSql + ")";
            case "hashCode" -> System.identityHashCode(p);
            case "equals" -> p == a[0];
            default -> throw new SQLFeatureNotSupportedException("미니 드라이버는 " + m.getName() + "을 지원하지 않아요");
        });
    }

    static final java.util.concurrent.ScheduledExecutorService TIMER = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> { Thread t = new Thread(r, "query-timeout"); t.setDaemon(true); return t; });

    interface Work { PgWire.Result run() throws Exception; }

    /** setQueryTimeout: pgjdbc처럼 시간이 지나면 타이머가 취소 요청을 보내요. 질의는 서버에서 57014로 끝나요. */
    static PgWire.Result timed(PgWire w, int seconds, Work work) throws Exception {
        if (seconds <= 0) return work.run();
        var task = TIMER.schedule(() -> { try { w.cancel(); } catch (java.io.IOException ignored) { } }, seconds, java.util.concurrent.TimeUnit.SECONDS);
        try { return work.run(); } finally { task.cancel(false); }
    }

    static String dollar(String jdbcSql) {                      // JDBC의 ? 를 PostgreSQL의 $1, $2… 로
        StringBuilder sql = new StringBuilder();
        int n = 0;
        boolean quoted = false;
        for (char c : jdbcSql.toCharArray()) {
            if (c == '\'') quoted = !quoted;
            if (c == '?' && !quoted) sql.append('$').append(++n); else sql.append(c);
        }
        return sql.toString();
    }

    static List<String> values(String jdbcSql, Map<Integer, String> params) throws SQLException {
        int n = 0;
        boolean quoted = false;
        for (char c : jdbcSql.toCharArray()) { if (c == '\'') quoted = !quoted; if (c == '?' && !quoted) n++; }
        List<String> values = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            if (!params.containsKey(i)) throw new SQLException(i + "번 매개변수가 정해지지 않았어요", "07001");
            values.add(params.get(i));
        }
        return values;
    }

    static PgWire.Result exec(PgWire w, String preparedSql, Object[] a, Map<Integer, String> params) throws Exception {
        if (preparedSql == null) return w.simpleQuery((String) a[0]);
        return w.extendedQuery(dollar(preparedSql), values(preparedSql, params));
    }

    static int count(String tag) { String[] f = tag.split(" "); try { return Integer.parseInt(f[f.length - 1]); } catch (NumberFormatException e) { return 0; } }

    // ── ResultSet ─────────────────────────────────────────────────
    /** w가 null이 아니면 행을 다 읽었을 때 포털에서 fetch개씩 더 가져와요. */
    static ResultSet resultSet(PgWire.Result r, PgWire w, int fetch) {
        int[] cursor = { -1 };
        boolean[] wasNull = { false };
        boolean[] more = { w != null && w.suspended };
        @SuppressWarnings("unchecked") List<String[]>[] buf = new List[] { r.rows() };
        return (ResultSet) proxy(ResultSet.class, (p, m, a) -> {
            switch (m.getName()) {
                case "next":
                    if (++cursor[0] < buf[0].size()) return true;
                    if (!more[0]) return false;
                    buf[0] = null;                                          // 앞 묶음은 버려요 — 메모리에는 한 묶음만
                    buf[0] = w.fetchMore(fetch).rows();
                    more[0] = w.suspended;
                    cursor[0] = 0;
                    return !buf[0].isEmpty();
                case "close": return null;
                case "wasNull": return wasNull[0];
                case "findColumn": return col(r, (String) a[0]) + 1;
                case "toString": return "MiniResultSet" + r.columns();
                case "hashCode": return System.identityHashCode(p);
                case "equals": return p == a[0];
            }
            if (!m.getName().startsWith("get") || a == null || a.length != 1) throw new SQLFeatureNotSupportedException("미니 드라이버는 " + m.getName() + "을 지원하지 않아요");
            int idx = a[0] instanceof Integer i ? i - 1 : col(r, (String) a[0]);
            if (cursor[0] < 0 || cursor[0] >= buf[0].size()) throw new SQLException("커서가 행 위에 있지 않아요", "24000");
            String v = buf[0].get(cursor[0])[idx];
            wasNull[0] = v == null;
            return switch (m.getName()) {
                case "getString" -> v;
                case "getInt" -> v == null ? 0 : Integer.parseInt(v);
                case "getLong" -> v == null ? 0L : Long.parseLong(v);
                case "getBigDecimal" -> v == null ? null : new BigDecimal(v);
                case "getBoolean" -> "t".equals(v);
                case "getObject" -> v;
                default -> throw new SQLFeatureNotSupportedException(m.getName());
            };
        });
    }

    static int col(PgWire.Result r, String name) throws SQLException {
        int i = r.columns().indexOf(name.toLowerCase());
        if (i < 0) throw new SQLException("그런 열이 없어요: " + name, "42703");
        return i;
    }

    @FunctionalInterface interface H { Object call(Object proxy, Method m, Object[] a) throws Exception; }

    @SuppressWarnings("unchecked")
    static <T> T proxy(Class<T> type, H h) {
        return (T) Proxy.newProxyInstance(PgDriver.class.getClassLoader(), new Class<?>[] { type }, (p, m, a) -> {
            try { return h.call(p, m, a); }
            catch (SQLException e) { throw e; }
            catch (Exception e) { throw new SQLException(e.getMessage(), "08006", e); }
        });
    }

    @Override public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) { return new DriverPropertyInfo[0]; }
    @Override public int getMajorVersion() { return 0; }
    @Override public int getMinorVersion() { return 1; }
    @Override public boolean jdbcCompliant() { return false; }
    @Override public Logger getParentLogger() throws SQLFeatureNotSupportedException { throw new SQLFeatureNotSupportedException(); }
}
