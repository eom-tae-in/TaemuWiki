package bike.ride;

import bike.reward.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 보낼 것을 꺼내 받는 쪽에 넘겨요. 이 프로젝트에서는 Kafka 대신 바로 불러요. */
@Component @Profile("ride")
public class RewardRelay {
    private final RideOutbox outbox;
    private final RewardReader reader;
    private final RewardDesk desk;
    public RewardRelay(RideOutbox outbox, RewardReader reader, RewardDesk desk) { this.outbox = outbox; this.reader = reader; this.desk = desk; }

    // #region deliver
    public void deliver() {
        for (var row : outbox.unsent()) {
            desk.receive(reader.read(row.body()));      // 받는 쪽이 커밋해요
            outbox.markSent(row);                       // 여기 앞에서 죽으면 또 보내요
        }
    }
    // #endregion
}
