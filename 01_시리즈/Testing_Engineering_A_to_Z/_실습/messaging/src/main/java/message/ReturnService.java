package message;

import bike.reward.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 반납을 저장하면서 보낼 이벤트도 함께 적어요. */
@Service
public class ReturnService {
    private final JdbcClient jdbc;
    private final RewardWriter writer;
    public ReturnService(JdbcClient jdbc, RewardWriter writer) { this.jdbc = jdbc; this.writer = writer; }

    // #region return
    /** 둘 다 저장되거나 둘 다 없어요. 아직 아무것도 보내지 않아요. */
    @Transactional
    public void giveBack(String ride, String rider, String eventId) {
        jdbc.sql("INSERT INTO ride_return VALUES ('A', ?, ?)")
                .params(ride, rider).update();
        var event = new RewardEvent(eventId, 1, "A", ride, rider, "RETURN", 200);
        jdbc.sql("""
                INSERT INTO outbox (event_id, rider_id, body, sent)
                VALUES (?, ?, ?, FALSE)""")
                .params(eventId, rider, writer.write(event)).update();
    }
    // #endregion
}
