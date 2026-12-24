package moduta;

import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;

/** 조건부 UPDATE에서 지킴이를 하나씩 빼 봐요. 무엇을 뺄지는 시험이 정해요. */
@Component
@ConditionalOnProperty(name = "moduta.approver", havingValue = "stripped")
class StrippedApprover implements Approver {
    static volatile Set<String> without = Set.of();
    private final JdbcClient jdbc; private final TransactionTemplate tx, alone;
    StrippedApprover(JdbcClient j, PlatformTransactionManager m) { jdbc = j; tx = new TransactionTemplate(m); alone = new TransactionTemplate(m); alone.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW); }

    @Override public Approved attempt(Approve c, int seen) {
        if (!without.contains("한 트랜잭션")) return tx.execute(s -> { hold(c, seen); return save(c, seen); });
        alone.executeWithoutResult(s -> hold(c, seen));             // 자전거만 먼저 커밋해요
        return tx.execute(s -> save(c, seen));
    }
    // #region hold
    private void hold(Approve c, int seen) {
        String sql = "UPDATE bike"
                + " SET bike_state = 'HELD', version_no = version_no + 1"
                + " WHERE tenant_id = :t AND bike_id = :b"
                + (without.contains("상태 조건")
                    ? "" : " AND bike_state = 'AVAILABLE'")
                + (without.contains("번호 조건") ? "" : " AND version_no = :v");
        // #endregion
        var q = jdbc.sql(sql).param("t", c.tenantId()).param("b", c.bikeId()); if (sql.contains(":v")) q = q.param("v", seen);
        if (q.update() != 1) throw new Lost();
    }
    private Approved save(Approve c, int seen) {
        var done = new Approved(Ids.approval(), c.bikeId(), seen + 1, "HELD");
        jdbc.sql("INSERT INTO approval VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)").params(c.tenantId(), done.approvalId(), c.riderId(), c.key(), c.bikeId(), done.heldVersion()).update();
        return done;
    }
}
