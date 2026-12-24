package bike.outbox;

import bike.view.SharedCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 적어 둔 일을 Redis에 옮겨요. 앱이 죽었다 켜져도, Redis가 꺼졌다 켜져도 남은 줄부터 이어 가요. */
@Component
public class OutboxRelay {
    static final int MOST = 100;
    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private final Outbox outbox; private final SharedCache cache; private final TransactionTemplate tx;
    public OutboxRelay(Outbox outbox, SharedCache cache, TransactionTemplate tx) { this.outbox = outbox; this.cache = cache; this.tx = tx; }

    // #region relay
    /** 한 묶음을 옮기고, 옮긴 수를 돌려줘요. */
    public int once() {
        Integer moved = tx.execute(status -> {
            int done = 0;
            for (var row : outbox.waiting(MOST)) {
                try { cache.changed(row.bike()); }          // 1. Redis에 새 버전을 알리고
                catch (DataAccessException redisDown) {     //    안 되면 표시하지 않고 멈춰요
                    log.warn("남겨 두고 다음에 다시 해요: {}", redisDown.getMessage());
                    break;
                }
                outbox.published(row.id());                 // 2. 그다음 표시해요
                done++;
            }
            return done;
        });
        return moved;
    }
    // #endregion

    @Component
    @ConditionalOnProperty(name = "bike.relay.on", matchIfMissing = true)
    static class Clock {
        private final OutboxRelay relay;
        Clock(OutboxRelay relay) { this.relay = relay; }
        @Scheduled(fixedDelayString = "${bike.relay.every:200ms}")
        void tick() { while (relay.once() == MOST) { } }
    }
}
