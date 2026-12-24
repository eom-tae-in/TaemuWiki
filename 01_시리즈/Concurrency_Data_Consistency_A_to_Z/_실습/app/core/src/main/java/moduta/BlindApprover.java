package moduta;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 비교 0 · 일부러 틀린 구현: 조건 없이 바꾸고, 바뀐 번호를 다시 읽어 승인을 넣어요. */
// #region blind
@Component
@ConditionalOnProperty(name = "moduta.approver", havingValue = "blind")
public class BlindApprover implements Approver {
    private final JdbcClient jdbc;
    BlindApprover(JdbcClient jdbc) { this.jdbc = jdbc; }

    @Override @Transactional
    public Approved attempt(Approve c, int seen) {            // seen을 쓰지 않아요
        jdbc.sql("UPDATE bike"
                + " SET bike_state = 'HELD', version_no = version_no + 1"
                + " WHERE tenant_id = ? AND bike_id = ?")
                .params(c.tenantId(), c.bikeId()).update();
        int version = jdbc.sql("SELECT version_no FROM bike"
                + " WHERE tenant_id = ? AND bike_id = ?")
                .params(c.tenantId(), c.bikeId()).query(Integer.class).single();
        var result = new Approved(Ids.approval(), c.bikeId(), version, "HELD");
        jdbc.sql("INSERT INTO approval VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)")
                .params(c.tenantId(), result.approvalId(), c.riderId(),
                        c.key(), c.bikeId(), version).update();
        return result;
    }
}
// #endregion
