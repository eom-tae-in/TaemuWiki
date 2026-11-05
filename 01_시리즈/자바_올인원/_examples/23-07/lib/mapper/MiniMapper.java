package mapper;

import java.lang.annotation.*;
import java.lang.reflect.*;
import java.sql.*;
import java.util.*;
import java.util.regex.*;

/**
 * MyBatis 매퍼 인터페이스의 뼈대. 인터페이스 메서드에 붙은 SQL을 동적 프록시(19-05)가 실행하고 결과를 레코드로 바꿔요.
 *   #{이름} → ? 자리 + PreparedStatement 값(안전)      ${이름} → 글자 그대로 이어 붙이기(23-03의 위험)
 *   열 이름 team_id → 레코드 구성 요소 teamId (MyBatis의 mapUnderscoreToCamelCase)
 */
public final class MiniMapper {
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) public @interface Select { String value(); }
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.PARAMETER) public @interface Param { String value(); }

    /** MyBatis의 PersistenceException처럼: 매퍼 인터페이스는 체크 예외를 선언하지 않으니 언체크로 감싸요. */
    public static final class MapperException extends RuntimeException { MapperException(String m, Throwable c) { super(m, c); } }

    private static final Pattern PLACEHOLDER = Pattern.compile("([#$])\\{(\\w+)}");

    /** 마지막으로 만든 SQL(확인용) */
    public static volatile String lastSql;

    @SuppressWarnings("unchecked")
    public static <T> T create(Class<T> iface, Connection c) {
        return (T) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[] { iface }, (p, m, args) -> {
            if (m.getDeclaringClass() == Object.class) return m.invoke(new Object(), args);
            Select sel = m.getAnnotation(Select.class);
            Map<String, Object> named = new HashMap<>();
            Parameter[] ps = m.getParameters();
            for (int i = 0; i < ps.length; i++) named.put(ps[i].getAnnotation(Param.class).value(), args[i]);
            List<Object> values = new ArrayList<>();
            Matcher mt = PLACEHOLDER.matcher(sel.value());
            StringBuilder sql = new StringBuilder();
            while (mt.find()) {
                Object v = named.get(mt.group(2));
                if (mt.group(1).equals("#")) { values.add(v); mt.appendReplacement(sql, "?"); }
                else mt.appendReplacement(sql, Matcher.quoteReplacement(String.valueOf(v)));   // ${}: 값이 SQL 글자가 돼요
            }
            mt.appendTail(sql);
            lastSql = sql.toString();
            Class<?> rowType = m.getReturnType() == List.class
                    ? (Class<?>) ((ParameterizedType) m.getGenericReturnType()).getActualTypeArguments()[0] : m.getReturnType();
            List<Object> rows = new ArrayList<>();
            try (PreparedStatement st = c.prepareStatement(lastSql)) {
                for (int i = 0; i < values.size(); i++) st.setObject(i + 1, values.get(i));
                try (ResultSet rs = st.executeQuery()) { while (rs.next()) rows.add(toRecord(rs, rowType)); }
            } catch (SQLException e) {
                throw new MapperException("매퍼 실행 실패: " + lastSql, e);
            }
            if (m.getReturnType() == List.class) return rows;
            return rows.isEmpty() ? null : rows.get(0);
        });
    }

    static Object toRecord(ResultSet rs, Class<?> type) throws Exception {
        RecordComponent[] rc = type.getRecordComponents();
        Object[] vals = new Object[rc.length];
        Class<?>[] types = new Class<?>[rc.length];
        for (int i = 0; i < rc.length; i++) {
            String col = rc[i].getName().replaceAll("([A-Z])", "_$1").toLowerCase();   // teamId → team_id
            String s = rs.getString(col);
            types[i] = rc[i].getType();
            vals[i] = convert(s, types[i]);
        }
        return type.getDeclaredConstructor(types).newInstance(vals);
    }

    static Object convert(String s, Class<?> t) {
        if (t == String.class) return s;
        if (t == long.class) return s == null ? 0L : Long.parseLong(s);
        if (t == int.class) return s == null ? 0 : Integer.parseInt(s);
        if (t == Long.class) return s == null ? null : Long.valueOf(s);
        throw new IllegalArgumentException("지원하지 않는 타입 " + t);
    }
}
