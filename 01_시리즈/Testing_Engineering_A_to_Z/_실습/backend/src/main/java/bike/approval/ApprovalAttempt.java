package bike.approval;

import bike.approval.Refused.Code;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.function.Supplier;

/** 한 번의 시도. 메서드 하나가 트랜잭션 하나예요. */
@Component
public class ApprovalAttempt {
    private final BikeRepository bikes;
    private final ApprovalRepository approvals;
    private final Supplier<String> numbers;
    private final ApplicationEventPublisher events;

    ApprovalAttempt(BikeRepository bikes, ApprovalRepository approvals, Supplier<String> approvalNumbers, ApplicationEventPublisher events) {
        this.bikes = bikes;
        this.approvals = approvals;
        this.numbers = approvalNumbers;
        this.events = events;
    }

    // #region try
    @Transactional
    public Approval tryOnce(ApproveCommand c) {
        var done = approvals.findSame(c);
        if (done.isPresent()) return replay(done.get(), c);              // 전에 성공했으면 그 결과를

        Bike bike = bikes.findById(c.bikeId()).orElseThrow(() -> new Refused(Code.BIKE_NOT_FOUND));
        if (bikes.hold(c.bikeId(), bike.version()) == 0)                 // 내가 본 그대로일 때만 바꿔요
            throw new Refused(Code.BIKE_UNAVAILABLE);

        var approval = approvals.save(new Approval(numbers.get(), c, bike.version() + 1));
        events.publishEvent(new BikeHeld(c.tenant(), approval.number(), c.bikeNumber()));
        return approval;
    }
    // #endregion

    // #region again
    /** 졌을 때 새 트랜잭션에서 다시 봐요. 같은 요청이 먼저 끝났을 수도 있어요. */
    @Transactional(readOnly = true)
    public Approval readAgain(ApproveCommand c) {
        var done = approvals.findSame(c);
        if (done.isPresent()) return replay(done.get(), c);
        boolean held = bikes.findById(c.bikeId()).orElseThrow().state() == Bike.State.HELD;
        throw new Refused(held ? Code.BIKE_UNAVAILABLE : Code.BIKE_CHANGED);
    }

    private static Approval replay(Approval done, ApproveCommand c) {
        if (!done.bikeNumber().equals(c.bikeNumber())) throw new Refused(Code.KEY_REUSED);
        return done;
    }
    // #endregion

    // #region giveBack
    @Transactional
    public boolean giveBack(String tenant, String approvalNumber) {
        Approval a = approvals.findById(new ApprovalId(tenant, approvalNumber)).orElseThrow();
        return bikes.release(a.bikeId(), a.heldVersion()) == 1;
    }
    // #endregion
}
