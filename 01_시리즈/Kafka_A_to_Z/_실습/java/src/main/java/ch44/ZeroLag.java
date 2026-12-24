package ch44;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import lab.*;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;

/** 반납은 100건, 밀린 양은 0이에요. 그런데 원장에는 93건뿐이에요. 원본과 맞춰 보고 어디서 멈췄는지 찾아요. */
public class ZeroLag {
    // #region reconcile
    /** 10분 넘게 지났는데 지급이 없는 반납과, 그 사건이 마지막으로 보인 곳 */
    static final String MISSING = """
        SELECT CASE
                 WHEN o.sent_at IS NULL    THEN '1. 편지함에 남아 있음'
                 WHEN q.ticket IS NOT NULL THEN '2. 격리 장부에 있음'
                 WHEN i.event_id IS NULL   THEN '3. 보냈는데 받은 기록이 없음'
                 ELSE '4. 받았는데 지급이 없음' END AS 어디서,
               count(*), string_agg(r.ride_id, ',' ORDER BY o.seq)
        FROM ride r
        JOIN outbox o ON o.record_key = r.tenant_id || ':' || r.ride_id
        LEFT JOIN payout p ON (p.tenant_id, p.ride_id) = (r.tenant_id, r.ride_id)
        LEFT JOIN inbox i ON (i.tenant_id, i.event_id) = (r.tenant_id, o.event_id)
        LEFT JOIN quarantine q ON q.record_key = o.record_key AND q.state = 'OPEN'
        WHERE r.state = 'RETURNED' AND p.ride_id IS NULL
          AND r.returned_at < now() - interval '10 minutes'
        GROUP BY 1 ORDER BY 1""";
    // #endregion

    public static void main(String[] args) throws Exception {
        String topic = topic("zero", 1), group = group("rewards"); var tp = new TopicPartition(topic, 0);
        try (var pg = new Pg("zero", "returns", "rewards", "quarantine"); var p = producer(); var watch = new Watch()) {
            for (int i = 1; i <= 100; i++) {
                String ride = "R" + i, event = "E" + i;
                Returns.rent(pg, "A", ride);
                pg.tx(db -> { Returns.giveBack(db, "A", ride); Returns.put(db, topic, event, "A:" + ride, event + ",200"); return null; });
                if (i == 98) Returns.relay(pg, p);                 // 릴레이는 98건을 보내고 멈췄어요
            }
            pg.run("UPDATE ride SET returned_at = now() - interval '1 hour'");
            try (var c = consumer(group, "max.poll.records", 1)) {
                c.subscribe(List.of(topic));
                for (long next = 0; next < 98; ) for (var r : c.poll(Duration.ofMillis(200))) {
                    var e = Rewards.Event.of(r); next = r.offset() + 1;
                    if (e.ride().equals("R61")) {                  // 운영자가 급하다며 위치를 뒤로 옮겼어요. R61~R63을 건너뛰어요
                        c.seek(tp, 63); next = 63;
                    } else if (e.ride().equals("R31")) {
                        try { throw new java.sql.SQLTransientConnectionException("연결 없음"); }
                        catch (Exception swallowed) { }            // 예외를 삼키고 다음으로 가요
                    } else if (e.ride().equals("R47")) {
                        pg.run("INSERT INTO quarantine(origin, consumer, record_key, body, reason) VALUES (?, 'rewards', ?, ?, '규칙 없음')", topic + "-0@" + r.offset(), r.key(), r.value());
                    } else Rewards.apply(pg, e);
                    c.commitSync(Map.of(tp, new OffsetAndMetadata(next)));
                }
            }
            var row = watch.look(group, topic).get(0);
            say("[감시 화면] 저장한 위치 %d, 끝 %d → 밀린 양 %d", row.saved(), row.end(), row.lag());
            long back = pg.number("SELECT count(*) FROM ride WHERE state = 'RETURNED'"), paid = pg.number("SELECT count(*) FROM payout");
            say("[원본과 원장] 반납 %d건, 지급 %d건 → 빠진 것 %d건, %,d점", back, paid, back - paid, (back - paid) * 200);
            for (String s : pg.rows(MISSING)) say("  %s", s.replaceFirst(" (\\d+) (R[\\dR,]+)$", " → $1건 ($2)"));
        }
    }
}
