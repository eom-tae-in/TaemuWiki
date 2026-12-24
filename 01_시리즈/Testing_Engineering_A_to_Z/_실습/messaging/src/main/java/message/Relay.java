package message;

import org.apache.kafka.clients.producer.*;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.concurrent.TimeUnit;

/** Outbox에 남은 것을 Kafka로 옮겨요. */
public class Relay {
    private final JdbcClient jdbc;
    private final Producer<String, String> kafka;
    private final String topic;
    private final Crash crash;
    public Relay(JdbcClient jdbc, Producer<String, String> kafka, String topic, Crash crash) { this.jdbc = jdbc; this.kafka = kafka; this.topic = topic; this.crash = crash; }

    record Row(long seq, String riderId, String body) {}

    // #region publish
    public int publish() throws Exception {
        var rows = jdbc.sql("""
                SELECT seq, rider_id, body FROM outbox
                WHERE sent = FALSE ORDER BY seq""").query(Row.class).list();
        for (Row r : rows) {
            crash.at("보내기_전");
            kafka.send(new ProducerRecord<>(topic, r.riderId(), r.body()))
                    .get(10, TimeUnit.SECONDS);                     // 브로커의 확인을 받아요
            crash.at("확인받고_적기_전");
            jdbc.sql("UPDATE outbox SET sent = TRUE WHERE seq = ?")
                    .param(r.seq()).update();
        }
        return rows.size();
    }
    // #endregion
}
