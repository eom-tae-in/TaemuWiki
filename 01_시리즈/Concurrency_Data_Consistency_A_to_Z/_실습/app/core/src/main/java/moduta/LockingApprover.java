package moduta;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 비교 3 · 먼저 행을 잠그고, 잠근 뒤에 다시 확인해요. */
// #region locking
@Component
@ConditionalOnProperty(name = "moduta.approver", havingValue = "locking")
public class LockingApprover implements Approver {
    private final Bikes bikes; private final Approvals approvals;
    LockingApprover(Bikes b, Approvals a) { bikes = b; approvals = a; }

    @Override @Transactional
    public Approved attempt(Approve c, int seen) {
        var bike = bikes.findLocked(c.tenantId(), c.bikeId())   // 여기서 기다려요
                .orElseThrow(Lost::new);
        if (!bike.isAvailableAt(seen)) throw new Lost();        // 잠근 뒤의 값이에요
        bike.hold();
        bikes.flush();
        var approval = new Approval(c, Ids.approval(), bike.version());
        approvals.saveAndFlush(approval);
        return approval.toResult();
    }
}
// #endregion
