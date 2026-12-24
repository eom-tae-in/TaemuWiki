package bike.unlock;

import bike.approval.BikeHeld;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.*;

@Component @Profile("!ride")            // 11부에서는 RideBook과 이어진 UnlockDesk가 대신해요
class UnlockRequester {
    private final UnlockPort lock;
    UnlockRequester(UnlockPort lock) { this.lock = lock; }

    // #region after
    /** 승인이 정말 커밋된 다음에만 문을 열어요. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void open(BikeHeld held) { lock.send(held.approvalNumber(), held.bikeNumber()); }
    // #endregion
}
