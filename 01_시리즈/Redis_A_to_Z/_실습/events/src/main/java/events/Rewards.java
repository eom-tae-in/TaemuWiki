package events;

import lab.Db;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;

/** 반납 보상의 원장. 하나의 반납에는 규칙마다 한 번만 줘요. 받은 기록과 지급을 한 트랜잭션에 담아요. */
public class Rewards {
    // #region tables
    public static final String TABLES = """
            CREATE TABLE inbox (                 -- 이 소비자가 받아서 처리한 이벤트
                tenant_id VARCHAR(8), consumer_name VARCHAR(24), event_id VARCHAR(24),
                ride_id VARCHAR(24) NOT NULL, points INT NOT NULL,
                PRIMARY KEY (tenant_id, consumer_name, event_id)
            );
            CREATE TABLE reward (                -- 지급 원장. 반납과 규칙마다 한 줄
                tenant_id VARCHAR(8), ride_id VARCHAR(24), rule_name VARCHAR(16),
                rider_id VARCHAR(24) NOT NULL, points INT NOT NULL,
                PRIMARY KEY (tenant_id, ride_id, rule_name)
            );
            CREATE TABLE balance (tenant_id VARCHAR(8), rider_id VARCHAR(24), points INT NOT NULL,
                PRIMARY KEY (tenant_id, rider_id)
            );
            CREATE TABLE conflict (event_id VARCHAR(24), seen_points INT, came_points INT);
            """;
    // #endregion
    public static final String SEED = "INSERT INTO balance VALUES ('A','U1',1000)";
    final Db db;
    public Rewards(Db db) { this.db = db; }

    // #region pay
    public String handle(String tenant, String event, String ride, String rider,
                         int points) throws SQLException {
        try (var c = db.source.getConnection()) {
            c.setAutoCommit(false); String result;
            if (!insert(c, "INSERT INTO inbox VALUES (?,'rewards',?,?,?)",
                    tenant, event, ride, points))
                result = sameBody(c, tenant, event, ride, points)
                        ? "이미 받은 이벤트" : conflict(c, tenant, event, points);
            else if (!insert(c, "INSERT INTO reward VALUES (?,?,'RETURN',?,?)",
                    tenant, ride, rider, points))
                result = "이미 준 보상";                  // 다른 이벤트가 같은 반납을 가리켜요
            else {
                addPoints(c, tenant, rider, points);
                result = "지급";
            }
            c.commit();                                  // 받은 기록, 지급, 잔액이 함께 남아요
            return result;
        }
    }
    // #endregion

    static void addPoints(Connection c, String tenant, String rider, int points) throws SQLException {
        Db.update(c, "UPDATE balance SET points = points + ? WHERE tenant_id = ? AND rider_id = ?", points, tenant, rider);
    }
    /** 고유 키가 겹치면 false. MySQL에서는 이 문장만 취소되고 트랜잭션은 이어져요. */
    static boolean insert(Connection c, String sql, Object... args) throws SQLException {
        try { Db.update(c, sql, args); return true; }
        catch (SQLIntegrityConstraintViolationException already) { return false; }
    }
    static boolean sameBody(Connection c, String tenant, String event, String ride, int points) throws SQLException {
        return Db.rows(c, "SELECT ride_id, points FROM inbox WHERE tenant_id=? AND consumer_name='rewards' AND event_id=? FOR SHARE", tenant, event)
                .equals(List.of(ride + " " + points));
    }
    static String conflict(Connection c, String tenant, String event, int points) throws SQLException {
        Db.update(c, "INSERT INTO conflict SELECT event_id, points, ? FROM inbox WHERE tenant_id=? AND consumer_name='rewards' AND event_id=?", points, tenant, event);
        return "본문 충돌, 격리";
    }

    public String summary() {
        return "인정한 이벤트 " + db.one("SELECT COUNT(*) FROM inbox") + ", 지급 " + db.one("SELECT COUNT(*) FROM reward")
                + "건, 잔액 " + db.one("SELECT points FROM balance WHERE rider_id='U1'");
    }
}
