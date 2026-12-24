package ch26;

import static lab.Lab.*;

import java.util.*;
import lab.*;
import org.apache.kafka.clients.producer.ProducerRecord;

/** F06(폴링): 편지 20통을 나르는 릴레이가 "보냈음"을 적기 직전에 세 번 죽어요. */
public class SentNotMarked {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(Pg.of(args[0]), Integer.parseInt(args[1])); return; }
        String topic = topic("not-marked", 1);
        try (var pg = new Pg("not_marked", "returns", "rewards")) {
            for (int i = 1; i <= 20; i++) {
                String ride = "R" + i, event = "E" + i;
                Returns.rent(pg, "A", ride);
                pg.tx(db -> { Returns.giveBack(db, "A", ride); Returns.put(db, topic, event, "A:" + ride, event + ",200"); return null; });
            }
            for (int dieAt : new int[] {5, 4, 7, -1}) {                             // 이번에 켜서 몇 통째에 죽나
                spawn(SentNotMarked.class, pg.schema, "" + dieAt).waitFor();
                say("%s → 토픽 %d줄, \"보냈음\" %d통", dieAt < 0 ? "끝까지 실행" : dieAt + "통째를 보내고 적기 전에 죽음", end(topic, 0), pg.number("SELECT count(*) FROM outbox WHERE sent_at IS NOT NULL"));
            }
            var tally = new TreeMap<String, Integer>(); var ids = new HashSet<String>();
            for (var r : all(topic)) { var e = Rewards.Event.of(r); ids.add(e.id()); tally.merge(Rewards.apply(pg, e), 1, Integer::sum); }
            say("서로 다른 사건 %d건, 처리 결과 %s, 지급 %d건", ids.size(), tally, pg.number("SELECT count(*) FROM payout"));
        }
    }
    static void child(Pg pg, int dieAt) throws Exception {
        int n = 0;
        try (var p = producer(); var db = pg.open(); var r = db.createStatement().executeQuery("SELECT seq, topic, record_key, body FROM outbox WHERE sent_at IS NULL ORDER BY seq")) {
            while (r.next()) {
                p.send(new ProducerRecord<>(r.getString(2), r.getString(3), r.getString(4))).get();
                if (++n == dieAt) Runtime.getRuntime().halt(137);                    // 브로커의 답은 받았어요
                pg.run("UPDATE outbox SET sent_at = now() WHERE seq = ?", r.getLong(1));
            }
        }
    }
}
