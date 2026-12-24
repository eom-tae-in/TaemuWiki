package ch26;

import static lab.Lab.*;

import java.util.*;
import lab.*;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 편지를 맡은 릴레이가 얼어붙어서 맡은 기한이 지나요. 다른 릴레이가 가져간 뒤, 앞의 것이 깨어나요. */
public class Lease {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(Pg.of(args[0]), args[1], args[2].equals("slow")); return; }
        String topic = topic("lease", 1);
        try (var pg = new Pg("lease", "returns", "lease")) {
            pg.tx(db -> { Returns.put(db, topic, "E1", "A:R1", "E1,200"); return null; });
            var a = spawn(Lease.class, pg.schema, "릴레이A", "slow");
            await(10, "A가 맡기", () -> pg.rows("SELECT owner FROM outbox").equals(List.of("릴레이A")));
            signal(a, "STOP");
            say("A가 맡음 → %s. 보내기 전에 얼어붙음", pg.rows("SELECT owner, attempts FROM outbox"));
            var b = spawn(Lease.class, pg.schema, "릴레이B", "fast"); b.waitFor();
            System.out.print(new String(b.getInputStream().readAllBytes(), "UTF-8"));
            signal(a, "CONT"); a.waitFor();
            System.out.print(new String(a.getInputStream().readAllBytes(), "UTF-8"));
            say("토픽 %s, 편지함 %s", all(topic).stream().map(r -> r.offset() + "번 " + r.value()).toList(), pg.rows("SELECT owner, attempts, sent_at IS NOT NULL FROM outbox"));
        }
    }

    static void child(Pg pg, String me, boolean slow) throws Exception {
        try (var p = producer(); var db = pg.open()) {
            List<String> mine;
            // #region take
            String take = """
                UPDATE outbox SET owner = ?, attempts = attempts + 1,
                                  lease_until = now() + interval '2 seconds'
                WHERE seq = (SELECT seq FROM outbox
                             WHERE sent_at IS NULL AND coalesce(lease_until < now(), true)
                             ORDER BY seq LIMIT 1 FOR UPDATE SKIP LOCKED)
                RETURNING seq""";
            // #endregion
            while ((mine = Pg.rows(db, take, me)).isEmpty()) Thread.sleep(100);
            long seq = Long.parseLong(mine.get(0));
            if (slow) Thread.sleep(700);                                     // 이 사이에 얼려요
            var row = Pg.rows(db, "SELECT topic, record_key, body FROM outbox WHERE seq = ?", seq).get(0).split(" ");
            p.send(new ProducerRecord<>(row[0], row[1], row[2])).get();
            // #region mark
            int marked = Pg.run(db, "UPDATE outbox SET sent_at = now() WHERE seq = ? AND owner = ? AND sent_at IS NULL", seq, me);
            // #endregion
            say("%s: 보냄, \"보냈음\" 적기 → %s", me, marked == 1 ? "됨" : "0줄. 이미 내 것이 아니에요");
        }
    }
}
