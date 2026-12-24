package broken.ch27;

import bike.reward.*;
import bike.reward.RewardDesk.Told;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.HashSet;
import java.util.Set;

/** 결함: 키를 하나만 봐요. 이벤트 번호만 보거나, 업무 키만 봐요. */
public class OneKeyDesk {
    private final JdbcClient jdbc;
    private final boolean byEvent;
    private final Set<String> seen = new HashSet<>();
    public OneKeyDesk(JdbcClient jdbc, boolean byEvent) { this.jdbc = jdbc; this.byEvent = byEvent; }

    // #region wrong
    public Told receive(RewardEvent e) {
        String key = byEvent ? e.eventId() : e.rideId() + e.rule();     // 결함: 하나로 둘을 대신해요
        if (!seen.add(key)) return byEvent ? Told.SAME_EVENT : Told.SAME_WORK;
        pay(e);
        return Told.GRANTED;
    }
    // #endregion
    private void pay(RewardEvent e) {
        jdbc.sql("UPDATE wallet SET points = points + ?, version_no = version_no + 1 WHERE tenant_id = ? AND rider_id = ?").params(e.points(), e.tenant(), e.rider()).update();
    }
}
