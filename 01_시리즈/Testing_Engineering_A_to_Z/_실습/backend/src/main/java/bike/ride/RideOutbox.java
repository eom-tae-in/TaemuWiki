package bike.ride;

import bike.reward.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;

/** 보낼 보상 이벤트. 반납과 같은 트랜잭션에 적어요. */
@Repository @Profile("ride")
public class RideOutbox {
    public record Row(String tenantId, String eventId, String body) {}

    private final JdbcClient jdbc;
    private final RewardWriter writer;
    private final Ids ids;
    public RideOutbox(JdbcClient jdbc, RewardWriter writer, Ids ids) { this.jdbc = jdbc; this.writer = writer; this.ids = ids; }

    public void reward(Ride r) {
        var event = new RewardEvent(ids.next("E"), 1, r.tenantId(), r.rideId(), r.riderId(), "RETURN", 200);
        jdbc.sql("INSERT INTO ride_outbox VALUES (?, ?, ?, FALSE)").params(r.tenantId(), event.eventId(), writer.write(event)).update();
    }
    public List<Row> unsent() { return jdbc.sql("SELECT tenant_id, event_id, body FROM ride_outbox WHERE sent = FALSE ORDER BY event_id").query(Row.class).list(); }
    public void markSent(Row row) { jdbc.sql("UPDATE ride_outbox SET sent = TRUE WHERE tenant_id = ? AND event_id = ?").params(row.tenantId(), row.eventId()).update(); }
}
