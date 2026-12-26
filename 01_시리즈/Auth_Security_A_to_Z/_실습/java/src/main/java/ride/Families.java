package ride;

import static kit.Kit.*;
import static ride.Trip.s256;

import java.sql.Connection;
import java.sql.SQLException;

/** 갱신 토큰을 계열로 묶어 지켜요. 원문은 앱에만 있고 여기에는 해시만 있어요. */
public final class Families {
    private Families() { }

    // #region table
    public static final String[] TABLES = {"""
            CREATE TABLE refresh_family (
              id      VARCHAR(40) PRIMARY KEY,
              who     VARCHAR(40) NOT NULL,
              device  VARCHAR(40) NOT NULL,
              until   TIMESTAMP WITH TIME ZONE NOT NULL,   -- 늘어나지 않는 끝
              closed  BOOLEAN DEFAULT FALSE NOT NULL)""", """
            CREATE TABLE refresh_token (
              hash    VARCHAR(64) PRIMARY KEY,             -- 원문은 안 적어요
              family  VARCHAR(40) NOT NULL REFERENCES refresh_family,
              used_at TIMESTAMP WITH TIME ZONE)"""};
    // #endregion

    // #region rotate
    /** 옛 줄을 닫는 일과 새 줄을 적는 일을 거래 하나로 묶어요. */
    public static String rotate(Connection c, String old, String next)
            throws SQLException {
        c.setAutoCommit(false);
        try {
            int won = write(c, """
                    UPDATE refresh_token SET used_at = CURRENT_TIMESTAMP
                     WHERE hash = ? AND used_at IS NULL
                       AND EXISTS (SELECT 1 FROM refresh_family f
                                    WHERE f.id = refresh_token.family
                                      AND NOT f.closed
                                      AND f.until > CURRENT_TIMESTAMP)
                    """, s256(old));
            String answer;
            if (won == 1) {
                write(c, "INSERT INTO refresh_token(hash, family) "
                        + "SELECT ?, family FROM refresh_token WHERE hash = ?",
                        s256(next), s256(old));
                answer = "바꿈";
            } else {
                int closed = write(c, """
                        UPDATE refresh_family SET closed = TRUE
                         WHERE NOT closed AND id = (SELECT family FROM refresh_token
                                WHERE hash = ? AND used_at IS NOT NULL)
                        """, s256(old));
                answer = closed == 1 ? "다시 씀: 계열을 닫음" : "거절";
            }
            c.commit();
            return answer;
        } catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        finally { c.setAutoCommit(true); }
    }
    // #endregion

    public static void create(Connection c) { sql(c, "DROP TABLE IF EXISTS refresh_token", "DROP TABLE IF EXISTS refresh_family"); sql(c, TABLES); }
    /** 로그인 한 번. 첫 갱신 토큰을 돌려줘요. */
    public static String open(Connection c, String id, String who, String device, int days) {
        String first = Trip.random();
        write(c, "INSERT INTO refresh_family(id, who, device, until) VALUES (?,?,?, CURRENT_TIMESTAMP + CAST(? AS INTERVAL DAY))".replace("CAST(? AS INTERVAL DAY)", "INTERVAL '" + days + "' DAY"), id, who, device);
        write(c, "INSERT INTO refresh_token(hash, family) VALUES (?,?)", s256(first), id); return first;
    }
    /** 이 계열에서 지금 쓸 수 있는 줄의 수. */
    public static String live(Connection c, String id) { return one(c, "SELECT COUNT(*) FROM refresh_token t JOIN refresh_family f ON f.id = t.family WHERE f.id = ? AND t.used_at IS NULL AND NOT f.closed", id); }
}
