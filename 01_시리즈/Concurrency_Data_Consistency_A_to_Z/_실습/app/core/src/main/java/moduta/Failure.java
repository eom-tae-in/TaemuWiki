package moduta;

import java.sql.SQLException;
import org.springframework.dao.*;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.transaction.*;

/** 실패를 "그래서 무엇을 할까"로 나눠요. 예외의 이름보다 DB가 준 SQLSTATE를 먼저 봐요. */
// #region failure
public enum Failure {
    LOST, TRANSIENT, UNKNOWN, OTHER;

    public static Failure of(RuntimeException e) {
        for (Throwable t = e; t != null; t = t.getCause())
            if (t instanceof SQLException s && s.getSQLState() != null)
                switch (s.getSQLState()) {
                    case "40001", "40P01", "55P03" -> { return TRANSIENT; }
                    case "23505" -> { return LOST; }              // PostgreSQL
                    case "23000" -> { return s.getErrorCode() == 1062
                            ? LOST : OTHER; }                     // MySQL
                    default -> { if (s.getSQLState().matches("(08|57P).*"))
                            return UNKNOWN; }                     // 연결이 끊김
                }
        if (e instanceof Lost || e instanceof OptimisticLockingFailureException)
            return LOST;
        if (e instanceof CannotCreateTransactionException)
            return TRANSIENT;                       // 시작도 못 했어요
        if (e instanceof TransactionSystemException
                || e instanceof JpaSystemException)
            return UNKNOWN;                         // 커밋하다가 실패
        return OTHER;
    }
}
// #endregion
