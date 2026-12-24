package broken.ch30;

import bike.reward.RewardEvent;
import org.springframework.jdbc.core.simple.JdbcClient;

/** 결함: 이벤트 번호만 봐요. 번호가 다르면 같은 대여에도 또 줘요. */
public class EventOnlyDesk {
    private final JdbcClient jdbc;
    public EventOnlyDesk(JdbcClient jdbc) { this.jdbc = jdbc; }

    public String receive(RewardEvent e) {
        int first = jdbc.sql("INSERT IGNORE INTO inbox VALUES (?, 'reward', ?, ?)").params(e.tenant(), e.eventId(), e.meaning()).update();
        if (first == 1) jdbc.sql("UPDATE wallet SET points = points + ? WHERE tenant_id = ? AND rider_id = ?").params(e.points(), e.tenant(), e.rider()).update();
        return first == 1 ? "GRANTED" : "SAME_EVENT";
    }
}
