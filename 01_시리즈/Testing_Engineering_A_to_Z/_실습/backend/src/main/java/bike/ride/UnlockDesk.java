package bike.ride;

import bike.approval.BikeHeld;
import bike.ride.Lock.Told;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.*;

/** 승인이 커밋되면 문을 열고, 열린 것을 확인하면 대여를 시작해요. */
@Component @Profile("ride")
public class UnlockDesk {
    protected final Lock lock;
    private final RideBook book;
    public UnlockDesk(Lock lock, RideBook book) { this.lock = lock; this.book = book; }

    // #region open
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void open(BikeHeld held) {
        String command = book.commandFor(held.tenant(), held.approvalNumber());
        Told told = send(command, held.bikeNumber());
        if (told.opened()) book.started(held.tenant(), command, told.openedAt());
    }
    /** 여는 명령은 한 번만 보내요. 답이 없으면 같은 번호로 물어요. */
    protected Told send(String command, String bike) {
        Told told = lock.open(command, bike);
        return told.opened() ? told : lock.ask(command);
    }
    // #endregion
}
