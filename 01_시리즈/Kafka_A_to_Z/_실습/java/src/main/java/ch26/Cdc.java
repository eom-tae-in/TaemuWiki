package ch26;

import static lab.Lab.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import lab.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;

/** F06(CDC): 편지함 표의 변경 기록을 Debezium이 읽어 보내요. 도중에 일꾼을 죽이고, 다시 켰을 때 어디서부터 보내는지 봐요. */
public class Cdc {
    public static void main(String[] args) throws Exception {
        String topic = topic("cdc", 1);
        try (var pg = new Pg("cdc", "returns", "rewards")) {
            for (int i = 1; i <= 25; i++) Returns.rent(pg, "A", "R" + i);
            back(pg, topic, 1, 3);
            Connect.create(pg.schema, "outbox-connector.json", pg);
            await(30, "처음 있던 것", () -> end(topic, 0) == 3);
            say("커넥터를 만들기 전에 있던 편지 3통 → 토픽 %d줄 (처음 사진 찍기)", end(topic, 0));

            back(pg, topic, 4, 4);                                                    // 한 통을 보내며 걸린 시간
            long from = System.nanoTime(); await(30, "한 통", () -> end(topic, 0) == 4);
            say("새 편지 1통 → %s", (System.nanoTime() - from) / 1e9 < 2 ? "2초 안에 도착" : "2초 넘게 걸림");
            back(pg, topic, 5, 20); await(30, "스무 통", () -> end(topic, 0) == 20);
            say("20통까지 보냄. 토픽 %d줄, 편지함의 sent_at을 적은 줄 %d", end(topic, 0), pg.number("SELECT count(*) FROM outbox WHERE sent_at IS NOT NULL"));

            Connect.kill();
            back(pg, topic, 21, 25);
            await(30, "슬롯이 비는 것", () -> pg.rows("SELECT active FROM pg_replication_slots WHERE slot_name = ?", pg.schema).equals(List.of("false")));
            pg.run("CREATE TABLE other_work AS SELECT i, repeat(md5(i::text), 30) AS filler FROM generate_series(1, 40000) i");
            say("일꾼을 죽이고 5통 더. DB가 못 지우고 쥐고 있는 변경 기록 %d MB", pg.number("SELECT pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)::bigint / 1048576 FROM pg_replication_slots WHERE slot_name = ?", pg.schema));

            Connect.boot(); Connect.running(pg.schema);
            await(60, "스물다섯 통", () -> ids(topic).size() == 25);
            Thread.sleep(1500);
            var got = all(topic);
            say("다시 켠 뒤 → 토픽 %d줄, 서로 다른 사건 %d건, 두 번 나온 사건 %d건", got.size(), ids(topic).size(), got.size() - ids(topic).size());
            var tally = new TreeMap<String, Integer>();
            for (var r : got) tally.merge(Rewards.apply(pg, new Rewards.Event("A", r.key().substring(2), "U1", id(r), 200, "lab", topic, 0, r.offset())), 1, Integer::sum);
            say("모두 처리하면 → %s, 지급 %d건", tally, pg.number("SELECT count(*) FROM payout"));
            pg.tx(db -> { Returns.put(db, topic, "E26", "A:R26", "넣고 바로 지움"); return Pg.run(db, "DELETE FROM outbox WHERE event_id = 'E26'"); });
            await(30, "지운 편지", () -> ids(topic).contains("E26"));
            say("넣고 같은 트랜잭션에서 지운 편지 → 그래도 도착. 편지함에 남은 줄 %d", pg.number("SELECT count(*) FROM outbox WHERE event_id = 'E26'"));
            Connect.delete(pg.schema);
            await(30, "슬롯 놓기", () -> pg.number("SELECT count(*) FROM pg_replication_slots WHERE slot_name = ? AND active", pg.schema) == 0);
            pg.rows("SELECT pg_drop_replication_slot(?)", pg.schema); pg.run("DROP PUBLICATION " + pg.schema);     // 슬롯은 저절로 없어지지 않아요
        }
    }
    static void back(Pg pg, String topic, int from, int to) throws Exception {
        for (int i = from; i <= to; i++) { String ride = "R" + i, event = "E" + i; pg.tx(db -> { Returns.giveBack(db, "A", ride); Returns.put(db, topic, event, "A:" + ride, Returns.body(event, "A", ride)); return null; }); }
    }
    static String id(ConsumerRecord<String, String> r) { return new String(r.headers().lastHeader("id").value(), StandardCharsets.UTF_8); }
    static Set<String> ids(String topic) { var out = new HashSet<String>(); all(topic).forEach(r -> out.add(id(r))); return out; }
}
