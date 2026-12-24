package moduta;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 비교 1 · 기준 구현: 조건부 UPDATE와 승인 INSERT를 한 트랜잭션으로 묶어요. */
// #region conditional
@Component
@ConditionalOnProperty(name = "moduta.approver", havingValue = "conditional")
public class ConditionalApprover implements Approver {
    private final JdbcClient jdbc;
    ConditionalApprover(JdbcClient jdbc) { this.jdbc = jdbc; }

    @Override @Transactional
    public Approved attempt(Approve c, int seen) {
        int changed = jdbc.sql("""
                UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
                WHERE tenant_id = :tenant AND bike_id = :bike
                  AND bike_state = 'AVAILABLE' AND version_no = :seen
                """)
                .param("tenant", c.tenantId()).param("bike", c.bikeId())
                .param("seen", seen).update();
        if (changed != 1) throw new Lost();           // 되돌리고 밖에서 판정해요

        var result = new Approved(Ids.approval(), c.bikeId(), seen + 1, "HELD");
        jdbc.sql("""
                INSERT INTO approval (tenant_id, approval_id, rider_id,
                    operation_name, idem_key, bike_id, held_version)
                VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)
                """)
                .params(c.tenantId(), result.approvalId(), c.riderId(),
                        c.key(), c.bikeId(), result.heldVersion()).update();
        return result;                                // 커밋은 이 뒤에 일어나요
    }
}
// #endregion
