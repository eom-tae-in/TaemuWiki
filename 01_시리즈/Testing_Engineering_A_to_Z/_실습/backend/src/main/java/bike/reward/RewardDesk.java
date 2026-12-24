package bike.reward;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 반납 보상을 지갑에 더해요. 이벤트가 몇 번 와도 보상은 대여마다 한 번이에요. */
@Service
public class RewardDesk {
    public enum Told { GRANTED, SAME_EVENT, SAME_WORK, CONFLICT }
    static final String ME = "reward";

    private final JdbcClient jdbc;
    public RewardDesk(JdbcClient jdbc) { this.jdbc = jdbc; }

    // #region receive
    @Transactional
    public Told receive(RewardEvent e) {
        var before = jdbc.sql("SELECT meaning FROM inbox WHERE tenant_id = ? AND consumer_name = ? AND event_id = ?")
                .params(e.tenant(), ME, e.eventId()).query(String.class).optional();
        if (before.isPresent()) {
            if (before.get().equals(e.meaning())) return Told.SAME_EVENT;       // 같은 것이 다시 왔어요
            jdbc.sql("INSERT INTO event_conflict VALUES (?, ?, ?, ?)")
                    .params(e.tenant(), e.eventId(), before.get(), e.meaning()).update();
            return Told.CONFLICT;                                               // 번호만 같고 내용이 달라요
        }
        jdbc.sql("INSERT INTO inbox VALUES (?, ?, ?, ?)").params(e.tenant(), ME, e.eventId(), e.meaning()).update();

        boolean paid = jdbc.sql("SELECT COUNT(*) FROM reward_grant WHERE tenant_id = ? AND ride_id = ? AND rule_code = ?")
                .params(e.tenant(), e.rideId(), e.rule()).query(Integer.class).single() > 0;
        if (paid) return Told.SAME_WORK;                                        // 이벤트는 새것, 보상은 이미 준 것
        jdbc.sql("INSERT INTO reward_grant VALUES (?, ?, ?, ?, ?)")
                .params(e.tenant(), e.rideId(), e.rule(), e.rider(), e.points()).update();
        jdbc.sql("UPDATE wallet SET points = points + ?, version_no = version_no + 1 WHERE tenant_id = ? AND rider_id = ?")
                .params(e.points(), e.tenant(), e.rider()).update();
        return Told.GRANTED;
    }
    // #endregion
}
