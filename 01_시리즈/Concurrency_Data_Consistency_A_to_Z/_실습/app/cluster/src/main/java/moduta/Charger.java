package moduta;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/** 요금을 원장에 옮겨 적어요. 몇 번 부르든 원장은 "지금까지의 사실"과 같아져요. */
class Charger {
    record Rental(int rule, Instant started, Instant returned) { }
    final JdbcClient jdbc; final TransactionTemplate tx; Runnable afterRead = () -> { }; String lock = " FOR UPDATE";
    Charger(Db db) { jdbc = db.jdbc; tx = db.tx; }

    // #region charge
    /** asOf까지의 요금 가운데 원장에 없는 구간만 채워요. 새로 넣은 구간 수를 돌려줘요. */
    int charge(String rentalId, Instant asOf) {
        return tx.execute(s -> {
            Rental r = lockRental(rentalId);             // 같은 대여는 한 줄로
            int due = FeeKt.blocks(FeeKt.RULE_1, r.started(), r.returned(), asOf);
            Map<Integer, Integer> done = ledger(rentalId, r.rule());
            int added = 0;
            for (int block = 1; block <= due; block++) {
                Integer amount = done.get(block);
                if (amount == null) { insert(rentalId, r.rule(), block); added++; }
                else if (amount != FeeKt.RULE_1.getPrice())
                    throw new IllegalStateException("FEE_CONFLICT " + block);
            }
            return added;
        });
    }
    // #endregion

    // #region returned
    /** 실제 반납 시각을 적고, 잘못 부과한 구간은 지우지 않고 반대로 적어요. */
    int returned(String rentalId, Instant returnedAt) {
        return tx.execute(s -> {
            Rental r = lockRental(rentalId);
            if (r.returned() != null && !r.returned().equals(returnedAt))
                throw new IllegalStateException("RETURN_CONFLICT");
            int due = FeeKt.blocks(FeeKt.RULE_1, r.started(), returnedAt, returnedAt);
            jdbc.sql("UPDATE rental SET returned_at = ? "
                    + "WHERE tenant_id = 'A' AND rental_id = ?")
                    .params(utc(returnedAt), rentalId).update();
            return jdbc.sql("""
                    INSERT INTO fee_fix
                    SELECT f.tenant_id, f.rental_id, f.rule_version, f.block_no,
                           'LATE_RETURN', -f.amount
                    FROM fee_ledger f
                    LEFT JOIN fee_fix x
                      ON x.tenant_id = f.tenant_id AND x.rental_id = f.rental_id
                     AND x.rule_version = f.rule_version AND x.block_no = f.block_no
                     AND x.reason = 'LATE_RETURN'
                    WHERE f.tenant_id = 'A' AND f.rental_id = ? AND f.block_no > ?
                      AND x.block_no IS NULL
                    """).params(rentalId, due).update();
        });
    }
    // #endregion

    Rental lockRental(String id) {
        var r = jdbc.sql("SELECT rule_version, started_at, returned_at FROM rental WHERE tenant_id = 'A' AND rental_id = ?" + lock).param(id)
                .query((x, i) -> new Rental(x.getInt(1), instant(x.getObject(2, LocalDateTime.class)), instant(x.getObject(3, LocalDateTime.class)))).single();
        afterRead.run(); return r;
    }
    Map<Integer, Integer> ledger(String id, int rule) {
        var m = new HashMap<Integer, Integer>();
        jdbc.sql("SELECT block_no, amount FROM fee_ledger WHERE tenant_id = 'A' AND rental_id = ? AND rule_version = ?").params(id, rule).query(r -> { m.put(r.getInt(1), r.getInt(2)); });
        return m;
    }
    void insert(String id, int rule, int block) { jdbc.sql("INSERT INTO fee_ledger VALUES ('A', ?, ?, ?, ?)").params(id, rule, block, FeeKt.RULE_1.getPrice()).update(); }
    int net(String id) { return jdbc.sql("SELECT COALESCE((SELECT SUM(amount) FROM fee_ledger WHERE rental_id = ?), 0) + COALESCE((SELECT SUM(amount) FROM fee_fix WHERE rental_id = ?), 0)").params(id, id).query(Integer.class).single(); }
    String books(String id) {
        var a = jdbc.sql("SELECT block_no FROM fee_ledger WHERE rental_id = ? ORDER BY block_no").param(id).query(Integer.class).list();
        var b = jdbc.sql("SELECT block_no FROM fee_fix WHERE rental_id = ? ORDER BY block_no").param(id).query(Integer.class).list();
        return "부과 " + a + (b.isEmpty() ? "" : " 보정 " + b) + " 순액 " + net(id) + "원";
    }
    static LocalDateTime utc(Instant i) { return LocalDateTime.ofInstant(i, ZoneOffset.UTC); }
    static Instant instant(LocalDateTime t) { return t == null ? null : t.toInstant(ZoneOffset.UTC); }
}
