package lab;

import java.sql.*;
import org.apache.kafka.clients.producer.*;

/** 반납 서비스와, 편지함의 사건을 Kafka로 나르는 가장 단순한 릴레이. */
public final class Returns {
    private Returns() {}

    public static void rent(Pg pg, String tenant, String ride) throws SQLException { pg.run("INSERT INTO ride(tenant_id, ride_id, user_id, bike_id) VALUES (?, ?, 'U1', 'B17')", tenant, ride); }

    /** 대여 중일 때만 반납으로 바꿔요. 이미 반납했으면 거짓이에요. */
    public static boolean giveBack(Connection db, String tenant, String ride) throws SQLException {
        return Pg.run(db, "UPDATE ride SET state = 'RETURNED', returned_at = now() WHERE tenant_id = ? AND ride_id = ? AND state = 'RIDING'", tenant, ride) == 1;
    }

    public static String body(String eventId, String tenant, String ride) {
        return "{\"eventId\":\"%s\",\"eventType\":\"RideReturned\",\"schemaVersion\":1,\"tenantId\":\"%s\",\"rideId\":\"%s\",\"bikeId\":\"B17\"}".formatted(eventId, tenant, ride);
    }

    // #region put
    /** 보낼 사건을 편지함에 넣어요. 업무를 바꾼 것과 같은 연결(db)을 받아요. */
    public static void put(Connection db, String topic, String eventId, String key, String body)
            throws SQLException {
        Pg.run(db, "INSERT INTO outbox(event_id, topic, record_key, body) VALUES (?, ?, ?, ?)",
                eventId, topic, key, body);
    }
    // #endregion

    // #region relay
    /** 안 보낸 것을 순서대로 하나씩 보내고, 답을 받은 것만 "보냈음"으로 적어요. */
    public static int relay(Pg pg, KafkaProducer<String, String> producer)
            throws Exception {
        int sent = 0;
        try (var db = pg.open(); var s = db.createStatement();
             var r = s.executeQuery("""
                SELECT seq, topic, record_key, body FROM outbox
                WHERE sent_at IS NULL ORDER BY seq LIMIT 100""")) {
            while (r.next()) {
                var record = new ProducerRecord<>(r.getString("topic"),
                        r.getString("record_key"), r.getString("body"));
                producer.send(record).get();                                   // 답을 기다려요
                long seq = r.getLong("seq");
                pg.run("UPDATE outbox SET sent_at = now() WHERE seq = ?", seq);
                sent++;
            }
        }
        return sent;
    }
    // #endregion
}
