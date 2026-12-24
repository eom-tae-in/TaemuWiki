package message;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 지갑의 증분을 번호 순서대로만 더해요. 앞 번호가 비면 적어 두고 기다려요. */
@Service
public class WalletVersions {
    private final JdbcClient jdbc;
    public WalletVersions(JdbcClient jdbc) { this.jdbc = jdbc; }

    // #region receive
    /** 받은 것을 먼저 적고, 바로 다음 번호가 있는 동안 하나씩 더해요. */
    @Transactional
    public void receive(String rider, int version, int delta) {
        jdbc.sql("""
                SELECT points FROM wallet
                WHERE tenant_id = 'A' AND rider_id = ? FOR UPDATE""")
                .param(rider).query().singleValue();        // 한 지갑은 한 번에 하나만
        jdbc.sql("INSERT IGNORE INTO wallet_change VALUES ('A', ?, ?, ?)")
                .params(rider, version, delta).update();    // 같은 번호는 한 줄만
        while (addNext(rider) == 1) { }
    }
    private int addNext(String rider) {
        return jdbc.sql("""
                UPDATE wallet w JOIN wallet_change c
                  ON c.tenant_id = w.tenant_id AND c.rider_id = w.rider_id
                 AND c.version_no = w.version_no + 1
                SET w.points = w.points + c.delta, w.version_no = c.version_no
                WHERE w.tenant_id = 'A' AND w.rider_id = ?""").param(rider).update();
    }
    // #endregion

    // #region waiting
    /** 앞 번호가 안 와서 기다리는 것. 가장 앞의 빈 번호를 돌려줘요. */
    public java.util.Optional<Integer> missing(String rider) {
        return jdbc.sql("""
                SELECT w.version_no + 1 FROM wallet w WHERE w.tenant_id = 'A' AND w.rider_id = ?
                AND EXISTS (SELECT 1 FROM wallet_change c WHERE c.tenant_id = w.tenant_id
                            AND c.rider_id = w.rider_id AND c.version_no > w.version_no)""")
                .param(rider).query(Integer.class).optional();
    }
    // #endregion
}
