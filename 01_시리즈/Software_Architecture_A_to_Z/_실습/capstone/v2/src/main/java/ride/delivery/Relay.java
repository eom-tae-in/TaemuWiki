package ride.delivery;

import java.time.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ride.notice.Phone;
import ride.rental.PendingReturns;
import ride.rental.PendingReturns.Waiting;
import ride.rewards.ConflictingFact;

/** 못 보낸 일을 찾아 보내요. 어디까지 했는지는 DB에 있어서, 죽었다 켜져도 이어서 해요. */
@Component
public class Relay {
    private final PendingReturns pending; private final RewardGateway rewards; private final Phone phone;
    Relay(PendingReturns pending, RewardGateway rewards, Phone phone) { this.pending = pending; this.rewards = rewards; this.phone = phone; }

    //#region relay
    @Scheduled(fixedDelayString = "${relay.every}")
    public void tick() {
        pending.due(Instant.now(), 100).forEach(this::deliver);
    }
    private void deliver(Waiting w) {
        String tenant = w.event().tenant(), id = w.event().eventId();
        try {
            rewards.send(w.event());
            pending.acknowledge(tenant, id);
            tell(w);
        } catch (ConflictingFact e) {
            pending.hold(tenant, id, e.getMessage());        // 사람이 봐요
        } catch (RuntimeException e) {
            pending.failed(tenant, id, Instant.now().plus(wait(w)),
                    String.valueOf(e.getMessage()));         // 다시 해요
        }
    }
    //#endregion
    //#region tell
    /** 알림은 잃어도 되는 일이에요. 못 보냈다고 지급을 다시 하지 않아요. */
    private void tell(Waiting w) {
        try {
            phone.tell(w.event().tenant(), w.event().rider(),
                    w.event().rentalId() + "의 보상 결과가 나왔어요");
        } catch (RuntimeException ignored) { }
    }
    /** 0.2초, 0.4초, 0.8초 … 길어도 30초. */
    static Duration wait(Waiting w) {
        return Duration.ofMillis(
                Math.min(30_000, 200L << Math.min(w.attempts(), 10)));
    }
    //#endregion
}
