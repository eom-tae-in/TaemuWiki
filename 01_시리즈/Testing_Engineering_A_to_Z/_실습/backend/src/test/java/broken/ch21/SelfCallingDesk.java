package broken.ch21;

import bike.approval.*;
import org.springframework.transaction.annotation.Transactional;

/** 결함: 자기 메서드를 직접 불러서 {@code @Transactional}이 켜지지 않아요. */
public class SelfCallingDesk {
    private final BikeRepository bikes;
    private final ApprovalRepository approvals;
    public SelfCallingDesk(BikeRepository bikes, ApprovalRepository approvals) { this.bikes = bikes; this.approvals = approvals; }

    // #region wrong
    public Approval approve(ApproveCommand c) {
        return tryOnce(c);                              // 결함: 스프링을 거치지 않고 불러요
    }
    @Transactional
    public Approval tryOnce(ApproveCommand c) {
        if (bikes.hold(c.bikeId(), 7) == 0) throw new IllegalStateException("못 잡음");
        return approvals.save(new Approval("R1", c, 8));
    }
    // #endregion
}
