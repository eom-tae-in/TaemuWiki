package jdbc;

import java.lang.reflect.*;
import java.sql.*;
import java.util.*;

/** 연결을 감싸 실행된 SQL을 기록해요(p6spy·datasource-proxy 같은 도구의 뼈대). N+1을 세는 데 써요. */
public final class SqlLog {
    public final List<String> executed = Collections.synchronizedList(new ArrayList<>());

    public Connection wrap(Connection real) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] { Connection.class }, (p, m, a) -> {
            Object r = call(real, m, a);
            if (m.getName().equals("prepareStatement")) return watch((PreparedStatement) r, (String) a[0]);
            if (m.getName().equals("createStatement")) return watch((Statement) r, null);
            if (m.getName().equals("unwrap") && a[0] == Connection.class) return real;
            return r;
        });
    }

    private Object watch(Statement st, String sql) {
        Class<?> type = st instanceof PreparedStatement ? PreparedStatement.class : Statement.class;
        return Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] { type }, (p, m, a) -> {
            if (m.getName().startsWith("execute")) executed.add(sql != null ? sql : (String) a[0]);
            return call(st, m, a);
        });
    }

    private static Object call(Object target, Method m, Object[] a) throws Throwable {
        try { return m.invoke(target, a); } catch (InvocationTargetException e) { throw e.getCause(); }
    }

    public int count() { return executed.size(); }
    public void clear() { executed.clear(); }
}
