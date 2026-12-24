package moduta;

import static moduta.Db.*;

import java.util.concurrent.*;

/** 원장을 더해 지갑 잔액을 다시 만드는 사이에 새 지급이 들어와요. */
class RebuildWallet {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (boolean lock : new boolean[]{false, true}) {
                db.run("event.sql"); db.jdbc.sql("INSERT INTO reward_grant VALUES ('A', 'R1', 'RETURN', 200, 'E1')").update();        // 원장에는 있는데 지갑에는 빠진 200점
                var summed = new CountDownLatch(1); var go = new CountDownLatch(1); int before = balance(db);
                try (var pool = Executors.newFixedThreadPool(2)) {
                    var a = pool.submit(() -> { rebuild(db, lock, () -> { summed.countDown(); try { go.await(1, TimeUnit.SECONDS); } catch (InterruptedException e) { throw new IllegalStateException(e); } }); return null; });
                    summed.await();
                    var b = pool.submit(() -> new Rewards(db).accept(new Reward("A", "E2", "R2", "RETURN", 200, 9)));
                    if (!lock) { b.get(); go.countDown(); }                                     // 잠그지 않으면 그 사이에 끝나요
                    a.get(); b.get();
                }
                int ledger = 1000 + db.jdbc.sql("SELECT SUM(points) FROM reward_grant").query(Integer.class).single();
                say("%s: 전 %,d, 다시 만든 뒤 지갑 %,d, 원장으로는 %,d", lock ? "지갑을 잠그고 더함" : "더한 다음 덮어씀", before, balance(db), ledger); must((balance(db) == ledger) == lock, "예상과 달라요");
            }
        });
    }
    // #region rebuild
    /** 원장의 합을 구해 지갑에 적어요. 그 사이 지급은 지갑 행에서 기다려요. */
    static void rebuild(Db db, boolean lock, Runnable afterSum) {
        db.tx.executeWithoutResult(s -> {
            if (lock) db.jdbc.sql("""
                    SELECT balance FROM wallet
                    WHERE tenant_id = 'A' AND rider_id = 'U1' FOR UPDATE
                    """).query(Integer.class).single();
            int sum = db.jdbc.sql("SELECT SUM(points) FROM reward_grant")
                    .query(Integer.class).single();
            afterSum.run();                                              // 기록
            db.jdbc.sql("UPDATE wallet SET balance = ? WHERE rider_id = 'U1'")
                    .param(1000 + sum).update();
        });
    }
    // #endregion
    static int balance(Db db) { return db.jdbc.sql("SELECT balance FROM wallet WHERE rider_id = 'U1'").query(Integer.class).single(); }
}
