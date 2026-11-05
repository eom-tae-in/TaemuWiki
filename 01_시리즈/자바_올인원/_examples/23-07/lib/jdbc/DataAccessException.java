package jdbc;

/** 스프링의 DataAccessException 계층을 줄인 것. 체크 예외 SQLException을 의미별 언체크 예외로 바꿔요. */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String msg, Throwable cause) { super(msg, cause); }

    public String sqlState() { return getCause() instanceof java.sql.SQLException se ? se.getSQLState() : null; }

    public static class DataIntegrityViolationException extends DataAccessException { public DataIntegrityViolationException(String m, Throwable c) { super(m, c); } }
    public static class DuplicateKeyException extends DataIntegrityViolationException { public DuplicateKeyException(String m, Throwable c) { super(m, c); } }
    public static class ConcurrencyFailureException extends DataAccessException { public ConcurrencyFailureException(String m, Throwable c) { super(m, c); } }
    public static class DataAccessResourceFailureException extends DataAccessException { public DataAccessResourceFailureException(String m, Throwable c) { super(m, c); } }
    public static class BadSqlGrammarException extends DataAccessException { public BadSqlGrammarException(String m, Throwable c) { super(m, c); } }
    public static class UncategorizedSqlException extends DataAccessException { public UncategorizedSqlException(String m, Throwable c) { super(m, c); } }
    public static class IncorrectResultSizeException extends DataAccessException { public IncorrectResultSizeException(String m) { super(m, null); } }
}
