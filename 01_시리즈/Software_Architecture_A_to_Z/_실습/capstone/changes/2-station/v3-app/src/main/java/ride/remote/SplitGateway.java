package ride.remote;

import org.springframework.beans.factory.annotation.*;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import ride.delivery.RewardGateway;
import ride.rental.RentalReturned;
import ride.rewards.*;

/** 지역마다 지금 차례인 쪽에 건네요. 전달기는 어느 쪽인지 몰라요. */
@Component
@Primary
class SplitGateway implements RewardGateway {
    private final Credits here; private final RewardClient there; private final SplitStore store; private final MyRewards ledger; private final boolean shadow;
    SplitGateway(Credits here, RewardClient there, SplitStore store, @Qualifier("myRewards") MyRewards ledger, @Value("${rewards.shadow:false}") boolean shadow) { this.here = here; this.there = there; this.store = store; this.ledger = ledger; this.shadow = shadow; }

    //#region send
    @Override public void send(RentalReturned e) {
        var owner = store.in(() -> {
            var o = store.lock(e.tenant());
            if (o.who().equals("LOCAL")) here.post(e);   // 차례 확인과 한 커밋
            return o;
        });
        switch (owner.who()) {
            case "LOCAL" -> { if (shadow) compare(e); }
            case "REMOTE" -> store.learn(e, there.pay(e, owner.epoch()));
            default -> throw new IllegalStateException("지급할 쪽을 바꾸는 중이에요");
        }
    }
    //#endregion
    //#region shadow
    /** 새 쪽에는 계산만 물어요. 실패해도 진짜 지급에는 영향이 없어요. */
    private void compare(RentalReturned e) {
        String mine = ledger.paidFor(e.tenant(), e.rentalId())
                .map(i -> "PAID " + i.policy() + " " + i.points())
                .or(() -> ledger.unpaidFor(e.tenant(), e.rentalId())
                        .map(d -> d.why() + " " + d.policy() + " 0"))
                .orElse("없음"), its;
        try {
            var q = there.quote(e);
            its = q.status() + " " + q.policy() + " " + q.points();
        } catch (RuntimeException x) { its = "답 없음"; }
        store.db.update("INSERT INTO shadow_check VALUES(?,?,?,?) ON CONFLICT DO NOTHING", e.tenant(), e.eventId(), mine, its);
    }
    //#endregion
}
