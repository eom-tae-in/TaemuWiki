package pebble.bike;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 트랜잭션 한 번에 하는 일이에요. 성공하면 자전거와 승인 기록이 함께 커밋돼요. */
@Service
public class ApprovalWork {

    private final ApprovalStore approvals;
    private final ApprovalNumbers numbers;
    private final ApprovalProbe probe;

    ApprovalWork(ApprovalStore approvals, ApprovalNumbers numbers, ApprovalProbe probe) {
        this.approvals = approvals;
        this.numbers = numbers;
        this.probe = probe;
    }

    // #region attempt
    @Transactional
    public Approved attempt(ApproveCommand c, BikeHolder holder) {
        Optional<Approved> before = replay(c);        // 이미 성공한 요청인가?
        if (before.isPresent()) return before.get();
        probe.reached(ApprovalProbe.Step.KEY_CHECKED);

        int heldVersion = holder.hold(                // 자전거를 확보해요
                new BikeId(c.tenantId(), c.bikeId()));
        probe.reached(ApprovalProbe.Step.BIKE_HELD);

        Approval approval = new Approval(
                new ApprovalId(c.tenantId(), numbers.next()),
                c.rider().riderId(), c.key(), c.bikeId(), heldVersion);
        approvals.add(approval);                      // 승인을 기록해요
        probe.reached(ApprovalProbe.Step.APPROVAL_SAVED);
        return Approved.of(approval);
    }
    // #endregion

    // #region replay
    /** 같은 키의 성공 기록이 있으면 그때의 결과를 돌려줘요. 자전거가 다르면 키를 잘못 쓴 거예요. */
    @Transactional(readOnly = true)
    public Optional<Approved> replay(ApproveCommand c) {
        return approvals.findByKey(c.tenantId(), c.rider().riderId(), c.key())
                .map(found -> {
            if (!found.getBikeId().equals(c.bikeId()))
                throw new KeyReusedException();
            return Approved.of(found);
        });
    }
    // #endregion
}
