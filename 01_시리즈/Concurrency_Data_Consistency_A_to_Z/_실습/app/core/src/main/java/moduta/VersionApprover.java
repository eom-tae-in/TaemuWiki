package moduta;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 비교 2 · JPA의 @Version이 UPDATE에 번호 조건을 붙여 줘요. */
// #region version
@Component
@ConditionalOnProperty(name = "moduta.approver", havingValue = "version")
public class VersionApprover implements Approver {
    private final Bikes bikes; private final Approvals approvals;
    VersionApprover(Bikes b, Approvals a) { bikes = b; approvals = a; }

    @Override @Transactional
    public Approved attempt(Approve c, int seen) {
        var bike = bikes.findById(new Bike.Id(c.tenantId(), c.bikeId()))
                .orElseThrow(Lost::new);
        if (!bike.isAvailableAt(seen)) throw new Lost();
        bike.hold();
        bikes.flush();                 // 여기서 UPDATE. 번호가 다르면 여기서 져요
        var approval = new Approval(c, Ids.approval(), bike.version());
        approvals.saveAndFlush(approval);        // flush 뒤라 새 번호를 알아요
        return approval.toResult();
    }
}
// #endregion
