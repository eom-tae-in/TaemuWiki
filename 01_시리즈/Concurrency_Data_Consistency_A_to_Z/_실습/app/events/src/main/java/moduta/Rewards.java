package moduta;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/** 보상 소비자가 이벤트 하나를 처리해요. 수신 기록, 지급 원장, 지갑을 한 트랜잭션에 넣어요. */
class Rewards {
    enum Result { APPLIED, REPLAY, SAME_GRANT, CONFLICT }
    final JdbcClient jdbc; final TransactionTemplate tx; Runnable afterReceipt = () -> { };
    Rewards(Db db) { jdbc = db.jdbc; tx = db.tx; }

    // #region accept
    Result accept(Reward e) {
        try {
            return tx.execute(s -> apply(e));
        } catch (DuplicateKeyException someoneElse) {    // 같은 것을 동시에 처리함
            return tx.execute(s -> apply(e));            // 새 트랜잭션에서 다시 봐요
        }
    }

    private Result apply(Reward e) {
        String before = receipt(e);                      // 이 소식을 받았나?
        if (before != null)
            return before.equals(e.body()) ? Result.REPLAY : Result.CONFLICT;
        Integer paid = granted(e);                       // 이 보상을 줬나?
        if (paid != null && paid != e.points()) return Result.CONFLICT;
        saveReceipt(e);
        afterReceipt.run();                                              // 기록
        if (paid != null) return Result.SAME_GRANT;
        saveGrant(e);
        addToWallet(e.points());
        return Result.APPLIED;
    }
    // #endregion

    String receipt(Reward e) { return jdbc.sql("SELECT body FROM receipt WHERE tenant_id = ? AND consumer_name = 'rewards' AND event_id = ?").params(e.tenant(), e.eventId()).query(String.class).optional().orElse(null); }
    Integer granted(Reward e) { return jdbc.sql("SELECT points FROM reward_grant WHERE tenant_id = ? AND ride_id = ? AND rule_code = ?").params(e.tenant(), e.rideId(), e.rule()).query(Integer.class).optional().orElse(null); }
    void saveReceipt(Reward e) { jdbc.sql("INSERT INTO receipt VALUES (?, 'rewards', ?, ?)").params(e.tenant(), e.eventId(), e.body()).update(); }
    void saveGrant(Reward e) { jdbc.sql("INSERT INTO reward_grant VALUES (?, ?, ?, ?, ?)").params(e.tenant(), e.rideId(), e.rule(), e.points(), e.eventId()).update(); }
    void addToWallet(int points) { jdbc.sql("UPDATE wallet SET balance = balance + ? WHERE tenant_id = 'A' AND rider_id = 'U1'").param(points).update(); }
    int balance() { return jdbc.sql("SELECT balance FROM wallet WHERE rider_id = 'U1'").query(Integer.class).single(); }
}
