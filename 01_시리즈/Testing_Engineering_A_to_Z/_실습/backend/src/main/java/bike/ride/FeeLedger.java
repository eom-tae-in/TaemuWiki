package bike.ride;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** 요금 원장. 더하기만 하고 고치지 않아요. */
@Repository @Profile("ride")
public class FeeLedger {
    protected final JdbcClient jdbc;
    public FeeLedger(JdbcClient jdbc) { this.jdbc = jdbc; }

    // #region ledger
    /** 구간마다 한 번. 이미 있으면 그대로 둬요. */
    public void charge(Ride r, int block) {
        if (has("fee_charge", r, block)) return;
        write("fee_charge", r, block, FeeRule.WON);
    }
    /** 더 적은 구간마다 한 번씩 돌려줘요. 원래 줄은 지우지 않아요. */
    public void giveBackAfter(Ride r, int due) {
        for (int block = due + 1; has("fee_charge", r, block); block++)
            if (!has("fee_correction", r, block))
                write("fee_correction", r, block, -FeeRule.WON);
    }
    // #endregion

    private boolean has(String table, Ride r, int block) {
        return jdbc.sql("SELECT COUNT(*) FROM " + table + " WHERE tenant_id = ? AND ride_id = ? AND rule_version = ? AND block_no = ?")
                .params(r.tenantId(), r.rideId(), FeeRule.VERSION, block).query(Integer.class).single() > 0;
    }
    private void write(String table, Ride r, int block, int won) {
        jdbc.sql("INSERT INTO " + table + " (tenant_id, ride_id, rule_version, block_no, won) VALUES (?, ?, ?, ?, ?)").params(r.tenantId(), r.rideId(), FeeRule.VERSION, block, won).update();
    }

    /** 낼 돈. 부과와 보정을 모두 더해요. */
    public int won(String tenant, String ride) {
        return jdbc.sql("""
                SELECT COALESCE(SUM(won), 0) FROM (
                    SELECT won FROM fee_charge WHERE tenant_id = :t AND ride_id = :r
                    UNION ALL
                    SELECT won FROM fee_correction WHERE tenant_id = :t AND ride_id = :r) x""")
                .param("t", tenant).param("r", ride).query(Integer.class).single();
    }
}
