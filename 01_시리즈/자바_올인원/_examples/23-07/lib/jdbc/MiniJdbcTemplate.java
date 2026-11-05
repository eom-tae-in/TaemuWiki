package jdbc;

import java.sql.*;
import java.util.*;

/**
 * 스프링 JdbcTemplate의 뼈대: 연결 얻기·문장 만들기·값 묶기·결과 돌기·닫기·예외 번역을 대신하고,
 * 호출하는 쪽은 SQL과 "한 행을 객체로 바꾸는 법"(RowMapper)만 줘요. (템플릿 메서드 + 콜백)
 */
public final class MiniJdbcTemplate {
    @FunctionalInterface public interface RowMapper<T> { T mapRow(ResultSet rs, int rowNum) throws SQLException; }
    @FunctionalInterface public interface ConnectionSource { Connection get() throws SQLException; }

    private final ConnectionSource source;

    public MiniJdbcTemplate(ConnectionSource source) { this.source = source; }

    public <T> List<T> query(String sql, RowMapper<T> mapper, Object... args) {
        try (Connection c = source.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                for (int i = 0; rs.next(); i++) out.add(mapper.mapRow(rs, i));
                return out;
            }
        } catch (SQLException e) {
            throw translate(sql, e);
        }
    }

    public <T> T queryForObject(String sql, RowMapper<T> mapper, Object... args) {
        List<T> rows = query(sql, mapper, args);
        if (rows.size() != 1) throw new DataAccessException.IncorrectResultSizeException("1행을 기대했는데 " + rows.size() + "행: " + sql);
        return rows.get(0);
    }

    public int update(String sql, Object... args) {
        try (Connection c = source.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw translate(sql, e);
        }
    }

    private static void bind(PreparedStatement ps, Object[] args) throws SQLException {
        for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
    }

    /** SQLState로 예외를 분류해요. 스프링은 먼저 데이터베이스별 오류 코드 표를 보고, 없으면 SQLState로 분류해요. */
    static DataAccessException translate(String sql, SQLException e) {
        String s = e.getSQLState() == null ? "" : e.getSQLState();
        String msg = "[" + sql + "] " + e.getMessage();
        if (s.equals("23505")) return new DataAccessException.DuplicateKeyException(msg, e);
        if (s.startsWith("23")) return new DataAccessException.DataIntegrityViolationException(msg, e);
        if (s.startsWith("40")) return new DataAccessException.ConcurrencyFailureException(msg, e);
        if (s.startsWith("08")) return new DataAccessException.DataAccessResourceFailureException(msg, e);
        if (s.startsWith("42")) return new DataAccessException.BadSqlGrammarException(msg, e);
        return new DataAccessException.UncategorizedSqlException(msg, e);
    }

    /** close()를 해도 닫히지 않는 연결 하나를 계속 주는 출처(스프링의 SingleConnectionDataSource 같은 것). */
    public static ConnectionSource single(Connection c) {
        return () -> (Connection) java.lang.reflect.Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] { Connection.class },
                (p, m, a) -> {
                    if (m.getName().equals("close")) return null;
                    try { return m.invoke(c, a); } catch (java.lang.reflect.InvocationTargetException ex) { throw ex.getCause(); }
                });
    }
}
