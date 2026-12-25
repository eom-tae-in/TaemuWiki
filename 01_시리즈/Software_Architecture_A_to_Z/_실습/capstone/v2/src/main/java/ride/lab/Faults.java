package ride.lab;

import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;
import ride.delivery.RewardGateway;

/** 보상으로 가는 길을 감싸서 고장을 넣어요. 본래 코드는 이것을 몰라요. */
@Component
class Faults implements BeanPostProcessor {
    static volatile boolean down; static final AtomicInteger loseAnswer = new AtomicInteger();

    //#region wrap
    @Override public Object postProcessAfterInitialization(Object b, String name) {
        if (!(b instanceof RewardGateway real)) return b;
        return (RewardGateway) event -> {
            if (down) throw new IllegalStateException("보상이 답하지 않아요");
            real.send(event);
            if (loseAnswer.getAndUpdate(n -> Math.max(0, n - 1)) > 0)
                throw new IllegalStateException("답을 잃어버렸어요");
        };
    }
    //#endregion
}
