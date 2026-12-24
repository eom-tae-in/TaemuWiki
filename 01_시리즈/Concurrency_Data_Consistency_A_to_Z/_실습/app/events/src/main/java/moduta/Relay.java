package moduta;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.*;

/** Outbox에 남은 것을 순서대로 보내고 보냈다고 표시해요. */
class Relay {
    record Row(String id, String rideId, String body) { }
    final Db db; final Topic topic; final Producer<String, String> producer = Topic.producer(); Runnable afterSend = () -> { };
    Relay(Db db, Topic topic) { this.db = db; this.topic = topic; }

    // #region once
    /** 한 묶음을 보내고 보낸 수를 돌려줘요. 꺼지면 잠금이 풀려 다른 릴레이가 이어요. */
    int once() {
        return db.tx.execute(s -> {
            List<Row> rows = pick();                     // FOR UPDATE SKIP LOCKED
            for (Row r : rows) {
                send(r);                                 // 브로커의 확인까지 기다려요
                afterSend.run();                                         // 기록
                db.jdbc.sql("UPDATE outbox SET sent_at = CURRENT_TIMESTAMP(6) "
                        + "WHERE event_id = ?").param(r.id()).update();
            }
            return rows.size();
        });
    }
    // #endregion

    // #region pick
    /** 같은 대여의 앞 이벤트가 아직 안 갔으면 뒤 이벤트는 고르지 않아요. */
    List<Row> pick() {
        return db.jdbc.sql("""
                SELECT o.event_id, o.ride_id, o.body FROM outbox o
                WHERE o.sent_at IS NULL AND NOT EXISTS (
                    SELECT 1 FROM outbox p
                    WHERE p.tenant_id = o.tenant_id AND p.ride_id = o.ride_id
                      AND p.sent_at IS NULL AND p.version_no < o.version_no)
                ORDER BY o.created_at LIMIT 10
                FOR UPDATE OF o SKIP LOCKED
                """).query((r, i) -> new Row(r.getString(1), r.getString(2),
                        r.getString(3))).list();
    }
    // #endregion
    void send(Row r) {
        try { producer.send(new ProducerRecord<>(topic.name, r.rideId(), r.body())).get(10, TimeUnit.SECONDS); }
        catch (Exception e) { throw new IllegalStateException("보내지 못했어요. 표시하지 않고 다음에 다시", e); }
    }
    /** args: DB, 토픽, 꺼질 자리 */
    public static void main(String[] args) {
        var r = new Relay(new Db(args[0]), new Topic(args[1]));
        if (args[2].equals("보낸 직후")) r.afterSend = () -> { System.out.println("꺼짐 보낸 직후"); System.out.flush(); Runtime.getRuntime().halt(1); };
        int n = 0, k; while ((k = r.once()) > 0) n += k;
        System.out.println("릴레이 " + n + "건 보냄"); System.exit(0);
    }
}
