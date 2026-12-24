package bike.reward;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;

/** 반납 보상의 원장. 누가 몇 번 부르든 반납 하나에는 한 번만 줘요. */
@Component
public class RewardLedger {
    public record Ride(String tenant, String id, String rider) { }
    public static final int POINTS = 200; static final String RULE = "RETURN";
    private final JdbcClient db; private final TransactionTemplate tx;
    public RewardLedger(JdbcClient db, TransactionTemplate tx) { this.db = db; this.tx = tx; }

    // #region pay
    /** 원장과 잔액을 한 트랜잭션에서 바꿔요. 이미 준 반납이면 false예요. */
    public boolean pay(Ride r) {
        try {
            tx.executeWithoutResult(status -> {
                db.sql("INSERT INTO reward VALUES (?, ?, ?, ?, ?)")
                        .params(r.tenant(), r.id(), RULE, r.rider(), POINTS).update();
                add(r.tenant(), r.rider(), POINTS);
            });
            return true;
        } catch (DuplicateKeyException already) { return false; }
    }
    // #endregion
    private void add(String tenant, String rider, int points) {
        db.sql("INSERT INTO balance VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE points = points + ?").params(tenant, rider, points, points).update();
    }

    // #region unpaid
    /** 반납은 있는데 지급이 없는 것. 정산도, 빠진 것 찾기도 이 질문 하나로 해요. */
    public List<Ride> unpaid(String tenant, LocalDate from, LocalDate to, int most) {
        return db.sql("""
                SELECT r.tenant_id, r.ride_id, r.rider_id FROM ride r
                LEFT JOIN reward w ON w.tenant_id = r.tenant_id
                 AND w.ride_id = r.ride_id AND w.rule_name = 'RETURN'
                WHERE r.tenant_id = ? AND r.returned_at >= ? AND r.returned_at < ?
                  AND w.ride_id IS NULL
                ORDER BY r.returned_at LIMIT ?
                """).params(tenant, from, to, most)
                .query((r, n) -> new Ride(r.getString(1), r.getString(2),
                        r.getString(3))).list();
    }
    // #endregion

    // #region wrong
    /** 잔액이 원장의 합과 다른 사람. 두 번 준 것이 여기서 드러나요. */
    public List<String> offBalance(String tenant) {
        return db.sql("""
                SELECT b.rider_id, b.points - COALESCE(SUM(w.points), 0) AS extra
                FROM balance b LEFT JOIN reward w
                  ON w.tenant_id = b.tenant_id AND w.rider_id = b.rider_id
                WHERE b.tenant_id = ? GROUP BY b.rider_id, b.points HAVING extra <> 0
                ORDER BY b.rider_id
                """).param(tenant).query((r, n) -> r.getString(1) + " " + r.getInt(2)).list();
    }
    /** 원천에 없는 반납에 준 것. */
    public List<String> noSource(String tenant) {
        return db.sql("""
                SELECT w.ride_id FROM reward w LEFT JOIN ride r
                  ON r.tenant_id = w.tenant_id AND r.ride_id = w.ride_id
                WHERE w.tenant_id = ? AND w.rule_name = 'RETURN' AND r.ride_id IS NULL
                ORDER BY w.ride_id
                """).param(tenant).query(String.class).list();
    }
    // #endregion

    // #region undo
    /** 원천 없는 지급을 되돌려요. 지우지 않고 반대 줄을 더해요. 두 번 불러도 한 번만 돼요. */
    public boolean undo(String tenant, String ride) {
        try {
            tx.executeWithoutResult(status -> {
                db.sql("""
                        INSERT INTO reward
                        SELECT tenant_id, ride_id, 'UNDO', rider_id, -points FROM reward
                        WHERE tenant_id = ? AND ride_id = ? AND rule_name = 'RETURN'
                        """).params(tenant, ride).update();
                db.sql("""
                        UPDATE balance b JOIN reward w USING (tenant_id, rider_id)
                        SET b.points = b.points + w.points
                        WHERE w.tenant_id = ? AND w.ride_id = ? AND w.rule_name = 'UNDO'
                        """).params(tenant, ride).update();
            });
            return true;
        } catch (DuplicateKeyException already) { return false; }
    }
    /** 잔액을 원장의 합으로 맞춰요. 원장이 옳다고 정해 두었기 때문에 할 수 있어요. */
    public int fixBalance(String tenant) {
        return db.sql("""
                UPDATE balance b JOIN (SELECT tenant_id, rider_id, SUM(points) p
                                       FROM reward GROUP BY tenant_id, rider_id) w
                  USING (tenant_id, rider_id)
                SET b.points = w.p WHERE b.tenant_id = ? AND b.points <> w.p
                """).param(tenant).update();
    }
    // #endregion
}
