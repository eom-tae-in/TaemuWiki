package pebble.lab;

import java.io.PrintWriter;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import java.util.logging.Logger;

import javax.sql.DataSource;

/**
 * DataSource를 감싸서 JDBC 호출을 SqlTrace에 적어요. 동작은 바꾸지 않고 그대로 전달만 해요.
 * Hibernate 로그보다 한 층 아래라서 commit과 rollback, 읽은 행 수, 배치 묶음까지 보여요.
 */
public final class JdbcSpy implements DataSource {

    private final DataSource target;

    private JdbcSpy(DataSource target) { this.target = target; }

    public static DataSource wrap(DataSource target) {
        return target instanceof JdbcSpy ? target : new JdbcSpy(target);
    }

    @Override public Connection getConnection() throws java.sql.SQLException {
        return connection(target.getConnection());
    }

    @Override public Connection getConnection(String user, String password) throws java.sql.SQLException {
        return connection(target.getConnection(user, password));
    }

    private static Connection connection(Connection real) {
        SqlTrace.add("connection 획득", null, List.of());
        return proxy(Connection.class, real, (m, args, result) -> {
            switch (m.getName()) {
                case "commit" -> SqlTrace.add("commit", null, List.of());
                case "rollback" -> SqlTrace.add(args == null ? "rollback" : "rollback to savepoint", null, List.of());
                case "setSavepoint" -> SqlTrace.add("savepoint", null, List.of());
                case "releaseSavepoint" -> SqlTrace.add("release savepoint", null, List.of());
                case "close" -> SqlTrace.add("connection 반납", null, List.of());
                case "prepareStatement", "prepareCall" -> {
                    return statement((PreparedStatement) result, (String) args[0]);
                }
                case "createStatement" -> { return statement((Statement) result, null); }
                default -> { }
            }
            return result;
        });
    }

    private static Statement statement(Statement real, String preparedSql) {
        TreeMap<Integer, String> binds = new TreeMap<>();
        List<String> batch = new ArrayList<>();
        Class<?> type = real instanceof PreparedStatement ? PreparedStatement.class : Statement.class;
        InvocationHandler h = (proxy, m, args) -> {
            String name = m.getName();
            if (name.startsWith("execute") && !name.equals("executeLargeUpdate") || name.equals("executeLargeUpdate")) {
                boolean batched = name.contains("Batch");
                String sql = preparedSql != null ? preparedSql
                        : batched ? String.join("; ", batch) : (String) args[0];
                List<String> shown = batched
                        ? List.of("묶음 " + batch.size() + "건")
                        : new ArrayList<>(binds.values());
                SqlTrace.Event e = SqlTrace.add(SqlTrace.kindOf(sql), sql, shown);
                try {
                    Object result = m.invoke(real, args);
                    if (result instanceof ResultSet rs) return resultSet(rs, e);
                    if (result instanceof Integer n) e.rows = n;
                    if (result instanceof Long n) e.rows = n.intValue();
                    if (result instanceof int[] each) e.rows = sum(each);
                    if (batched) batch.clear();
                    return result;
                } catch (InvocationTargetException x) {
                    Throwable t = x.getTargetException();
                    e.error = t.getClass().getSimpleName() + ": " + String.valueOf(t.getMessage()).lines().findFirst().orElse("");
                    throw t;
                }
            }
            if (name.startsWith("set") && args != null && args.length >= 2 && args[0] instanceof Integer i) {
                binds.put(i, name.equals("setNull") ? "null" : show(args[1]));
            }
            if (name.equals("addBatch")) batch.add(args == null ? String.valueOf(binds.values()) : (String) args[0]);
            if (name.equals("clearParameters")) binds.clear();
            return call(real, m, args);
        };
        return (Statement) Proxy.newProxyInstance(JdbcSpy.class.getClassLoader(), new Class<?>[] {type}, h);
    }

    /** 드라이버는 "행 수를 모른다"를 음수(SUCCESS_NO_INFO)로 돌려주기도 해요. */
    private static Integer sum(int[] each) {
        return Arrays.stream(each).anyMatch(n -> n < 0) ? null : Arrays.stream(each).sum();
    }

    private static ResultSet resultSet(ResultSet real, SqlTrace.Event e) {
        e.rows = 0;
        return proxy(ResultSet.class, real, (m, args, result) -> {
            if (m.getName().equals("next") && Boolean.TRUE.equals(result)) e.rows++;
            return result;
        });
    }

    /** Timestamp.toString()은 JVM 시간대로 바뀌어 보여서 UTC 순간으로 적어요. */
    private static String show(Object value) {
        if (value instanceof Timestamp t) return t.toInstant().toString();
        if (value instanceof byte[] b) return "byte[" + b.length + "]";
        return String.valueOf(value);
    }

    private interface After { Object apply(Method m, Object[] args, Object result) throws Throwable; }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, T real, After after) {
        return (T) Proxy.newProxyInstance(JdbcSpy.class.getClassLoader(), new Class<?>[] {type},
                (p, m, args) -> after.apply(m, args, call(real, m, args)));
    }

    private static Object call(Object real, Method m, Object[] args) throws Throwable {
        try {
            return m.invoke(real, args);
        } catch (InvocationTargetException e) {
            throw e.getTargetException();
        }
    }

    // 아래는 DataSource 계약을 그대로 넘기는 부분이에요
    @Override public PrintWriter getLogWriter() throws java.sql.SQLException { return target.getLogWriter(); }
    @Override public void setLogWriter(PrintWriter out) throws java.sql.SQLException { target.setLogWriter(out); }
    @Override public void setLoginTimeout(int seconds) throws java.sql.SQLException { target.setLoginTimeout(seconds); }
    @Override public int getLoginTimeout() throws java.sql.SQLException { return target.getLoginTimeout(); }
    @Override public Logger getParentLogger() { return Logger.getLogger("jdbc"); }
    @Override public boolean isWrapperFor(Class<?> c) throws java.sql.SQLException {
        return c.isInstance(target) || target.isWrapperFor(c);
    }
    @Override public <T> T unwrap(Class<T> c) throws java.sql.SQLException {
        return c.isInstance(target) ? c.cast(target) : target.unwrap(c);
    }
}
