package moduta;

import java.util.Map;

/** 연속된 번호가 붙은 변화량을 받아 잔액에 더해요. 빈 번호가 있으면 받아만 두고 기다려요. */
class Wallets {
    final Db db; Wallets(Db db) { this.db = db; }

    // #region change
    Move change(int version, int points) {
        return db.tx.execute(s -> {
            int have = lockVersion();                    // 이 지갑은 한 줄로
            Integer before = changeOf(version);
            Move move = before != null
                    ? (before == points ? Move.IGNORE : Move.CONFLICT)
                    : OrderedKt.onDelta(have, version);
            if (move != Move.APPLY && move != Move.HOLD) return move;
            keep(version, points);                       // 받은 사실을 먼저 남겨요
            applyWaiting();                              // 이어지는 만큼 더해요
            return move;
        });
    }
    // #endregion

    // #region waiting
    /** have + 1부터 끊기지 않고 이어지는 것만 더해요. */
    private void applyWaiting() {
        int next = lockVersion() + 1;
        for (Integer p; (p = changeOf(next)) != null; next++) {
            db.jdbc.sql("UPDATE wallet SET balance = balance + ?, version_no = ? "
                    + "WHERE tenant_id = 'A' AND rider_id = 'U1'")
                    .params(p, next).update();
            db.jdbc.sql("UPDATE wallet_change SET applied = 1 WHERE version_no = ?"
                    + " AND tenant_id = 'A' AND rider_id = 'U1'")
                    .param(next).update();
        }
    }
    // #endregion

    // #region resync
    /** 기준이 되는 곳에서 잔액과 번호를 통째로 받아요. 그 번호까지는 이미 든 것으로 봐요. */
    boolean resync(int version, int balance) {
        return db.tx.execute(s -> {
            if (version <= lockVersion()) return false;  // 더 오래된 사본
            db.jdbc.sql("UPDATE wallet SET balance = ?, version_no = ? "
                    + "WHERE tenant_id = 'A' AND rider_id = 'U1'")
                    .params(balance, version).update();
            db.jdbc.sql("UPDATE wallet_change SET applied = 1 "
                    + "WHERE tenant_id = 'A' AND rider_id = 'U1' "
                    + "AND version_no <= ?").param(version).update();
            applyWaiting();                              // 그 뒤에 온 것
            return true;
        });
    }
    // #endregion
    int lockVersion() { return db.jdbc.sql("SELECT version_no FROM wallet WHERE tenant_id = 'A' AND rider_id = 'U1' FOR UPDATE").query(Integer.class).single(); }
    Integer changeOf(int v) { return db.jdbc.sql("SELECT points FROM wallet_change WHERE tenant_id = 'A' AND rider_id = 'U1' AND version_no = ?").param(v).query(Integer.class).optional().orElse(null); }
    void keep(int v, int points) { db.jdbc.sql("INSERT INTO wallet_change (tenant_id, rider_id, version_no, points, applied) VALUES ('A', 'U1', ?, ?, 0)").params(v, points).update(); }
    String now() { return db.jdbc.sql("SELECT version_no, balance FROM wallet WHERE rider_id = 'U1'").query((r, i) -> "버전 " + r.getInt(1) + ", " + String.format("%,d점", r.getInt(2))).single(); }
    int waiting() { return db.count("wallet_change WHERE applied = 0"); }
}
