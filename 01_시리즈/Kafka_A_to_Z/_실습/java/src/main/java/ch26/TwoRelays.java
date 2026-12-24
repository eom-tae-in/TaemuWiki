package ch26;

import static lab.Lab.*;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import lab.*;
import org.apache.kafka.clients.producer.*;

/** 릴레이 두 대가 편지 1,200통(자전거 6대, 대마다 200번의 상태)을 함께 날라요. 두 번 간 것과 순서가 뒤집힌 것을 세요. */
public class TwoRelays {
    static final int BIKES = 6, EACH = 200;
    interface Relay { int round(Pg pg, KafkaProducer<String, String> p, Connection mine) throws Exception; }

    public static void main(String[] args) throws Exception {
        one("둘 다 안 보낸 것을 앞에서부터", TwoRelays::both);
        one("SKIP LOCKED로 겹치지 않게 나눠 갖기", TwoRelays::skip);
        one("열쇠 묶음마다 릴레이 한 대", TwoRelays::buckets);
    }

    static void one(String name, Relay relay) throws Exception {
        String topic = topic("two-relays", 1);
        try (var pg = new Pg("two_relays", "returns"); var pool = Executors.newFixedThreadPool(2)) {
            pg.tx(db -> { for (int v = 1; v <= EACH; v++) for (int b = 1; b <= BIKES; b++) Returns.put(db, topic, "B" + b + "-" + v, "A:B" + b, "" + v); return null; });
            var gate = new CyclicBarrier(2); var jobs = new ArrayList<Future<?>>();
            for (int i = 0; i < 2; i++) jobs.add(pool.submit(() -> {
                try (var p = producer("linger.ms", 0); var mine = pg.open()) {
                    p.partitionsFor(topic); gate.await();
                    while (pg.number("SELECT count(*) FROM outbox WHERE sent_at IS NULL") > 0) if (relay.round(pg, p, mine) == 0) Thread.sleep(5);
                }
                return null;
            }));
            for (var j : jobs) j.get();
            var last = new HashMap<String, Integer>(); var seen = new HashSet<String>(); int lines = 0, back = 0;
            for (var r : all(topic)) {
                lines++; int v = Integer.parseInt(r.value());
                if (seen.add(r.key() + "-" + v) && last.merge(r.key(), v, Math::max) != v) back++;      // 처음 보는 사건인데 이미 더 새것이 왔어요
            }
            say("%s", name); say("  토픽 %d줄(사건 %d건), 두 번 간 것 %d건, 자전거 안에서 순서가 뒤집힌 것 %s", lines, seen.size(), lines - seen.size(), back + "건");
        }
    }

    static int both(Pg pg, KafkaProducer<String, String> p, Connection mine) throws Exception {
        return send(pg.open(), p, "SELECT seq, topic, record_key, body FROM outbox WHERE sent_at IS NULL ORDER BY seq LIMIT 20");
    }
    static int skip(Pg pg, KafkaProducer<String, String> p, Connection mine) throws Exception {
        // #region skip
        String take = """
            SELECT seq, topic, record_key, body FROM outbox WHERE sent_at IS NULL
            ORDER BY seq LIMIT 20 FOR UPDATE SKIP LOCKED""";    // 남이 잡은 줄은 건너뛰어요
        // #endregion
        return send(pg.open(), p, take);
    }
    static int buckets(Pg pg, KafkaProducer<String, String> p, Connection mine) throws Exception {
        int sent = 0;
        for (int bucket = 0; bucket < 8; bucket++) {
            // #region bucket
            var lock = Pg.rows(mine, "SELECT pg_try_advisory_lock(26, ?)", bucket);
            if (lock.equals(List.of("false"))) continue;           // 다른 릴레이가 맡았어요
            String take = """
                SELECT seq, topic, record_key, body FROM outbox
                WHERE sent_at IS NULL AND abs(hashtext(record_key)) %% 8 = %d
                ORDER BY seq LIMIT 20""".formatted(bucket);
            // #endregion
            sent += send(pg.open(), p, take);
            Pg.rows(mine, "SELECT pg_advisory_unlock(26, ?)", bucket);
        }
        return sent;
    }

    /** 고른 것을 보내고, 모두 답을 받으면 "보냈음"을 한꺼번에 적어요. */
    static int send(Connection db, KafkaProducer<String, String> p, String take) throws Exception {
        try (db) {
            db.setAutoCommit(false);
            var seqs = new ArrayList<Long>(); var letters = new ArrayList<ProducerRecord<String, String>>(); var answers = new ArrayList<Future<RecordMetadata>>();
            try (var r = db.createStatement().executeQuery(take)) {
                while (r.next()) { seqs.add(r.getLong(1)); letters.add(new ProducerRecord<>(r.getString(2), r.getString(3), r.getString(4))); }
            }
            Thread.sleep(ThreadLocalRandom.current().nextInt(40));  // 꺼내서 보내기까지 걸리는 시간은 매번 달라요
            for (var letter : letters) answers.add(p.send(letter));
            for (var a : answers) a.get();
            Thread.sleep(3);                                       // 네트워크 너머의 브로커라면 이쯤 걸려요
            Pg.run(db, "UPDATE outbox SET sent_at = now() WHERE seq = ANY (?)", (Object) seqs.toArray(Long[]::new));
            db.commit();
            return seqs.size();
        }
    }
}
