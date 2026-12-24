package ch51;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.Future;
import lab.*;
import org.apache.kafka.clients.producer.*;

/** 받는 서비스가 1, 3, 10개로 늘 때, 원본 DB가 더 쓰는 양과 걸린 시간. 반납은 3,000건이에요. */
public class MoreServices {
    static final int N = 3000;

    static double mb(Pg pg, long from) throws Exception { return (pg.number("SELECT pg_wal_lsn_diff(pg_current_wal_lsn(), '0/0')::bigint") - from) / 1e6; }

    /** 100통씩 보내고, 답을 모두 받은 뒤 한 번에 표시해요. */
    static void relay(Pg pg, KafkaProducer<String, String> p, String topic) throws Exception {
        try (var db = pg.open()) {
            for (long from = 0; ; ) {
                var letters = Pg.rows(db, "SELECT seq || ' ' || body FROM outbox WHERE seq > ? ORDER BY seq LIMIT 100", from); if (letters.isEmpty()) return;
                var sent = new ArrayList<Future<RecordMetadata>>(); for (String l : letters) sent.add(p.send(new ProducerRecord<>(topic, l.substring(l.indexOf(' ') + 1)))); for (var s : sent) s.get();
                long to = Long.parseLong(letters.get(letters.size() - 1).split(" ")[0]); Pg.run(db, "UPDATE outbox SET sent_at = now() WHERE seq > ? AND seq <= ?", from, to); from = to;
            }
        }
    }
    static long bytes(String topic) throws Exception { try (var a = admin()) { return a.describeLogDirs(List.of(1)).allDescriptions().get().values().stream().flatMap(d -> d.values().stream()).flatMap(d -> d.replicaInfos().entrySet().stream()).filter(e -> e.getKey().topic().equals(topic)).mapToLong(e -> e.getValue().size()).sum(); } }

    static void one(int services, boolean kafka) throws Exception {
        try (var pg = new Pg("more", "returns"); var p = producer("linger.ms", 0)) {
            pg.run("CREATE TABLE job (seq bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, service int, body text)"); pg.run("CREATE INDEX ON job (service, seq)");
            String topic = kafka ? topic("more", 3) : ""; pg.run("CHECKPOINT"); long from = pg.number("SELECT pg_wal_lsn_diff(pg_current_wal_lsn(), '0/0')::bigint");
            try (var db = pg.open()) {
                db.setAutoCommit(false);
                for (int i = 0; i < N; i++) {
                    Pg.run(db, "INSERT INTO ride VALUES ('A', ?, 'U1', 'B17', 'RETURNED', now())", "R" + i);
                    if (kafka) Returns.put(db, topic, "E" + i, "A:R" + i, Returns.body("E" + i, "A", "R" + i));
                    else for (int s = 0; s < services; s++) Pg.run(db, "INSERT INTO job(service, body) VALUES (?, ?)", s, Returns.body("E" + i, "A", "R" + i));
                    db.commit();
                }
            }
            double written = mb(pg, from); long t0 = System.nanoTime(); var crew = new ArrayList<Thread>();
            if (kafka) relay(pg, p, topic);
            for (int s = 0; s < services; s++) {
                int me = s; String group = group("more" + s);
                var t = new Thread(() -> {
                    try {
                        int got = 0;
                        if (kafka) try (var c = consumer(group)) { c.subscribe(List.of(topic)); while (got < N) { got += c.poll(Duration.ofMillis(100)).count(); c.commitSync(); } }
                        else try (var db = pg.open()) { while (got < N) got += Pg.run(db, "DELETE FROM job WHERE seq IN (SELECT seq FROM job WHERE service = ? ORDER BY seq LIMIT 100 FOR UPDATE SKIP LOCKED)", me); }
                    } catch (Exception e) { e.printStackTrace(); }
                });
                t.start(); crew.add(t);
            }
            for (var t : crew) t.join();
            say("%s%s%s%s%s", wide(kafka ? "편지함과 Kafka" : "DB 작업 테이블", 18), wide(services + "개", 13), wide("%.1fMB".formatted(written), 19), wide("%.1fMB".formatted(mb(pg, from) - written), 20), kafka ? "%.1fMB".formatted(bytes(topic) / 1e6) : "0MB");
        }
    }

    public static void main(String[] args) throws Exception {
        say("%s%s%s%s%s", wide("반납 %,d건".formatted(N), 18), wide("받는 서비스", 13), wide("반납할 때 DB가 씀", 19), wide("나눠 줄 때 DB가 씀", 20), "토픽에 쌓임");
        for (boolean kafka : new boolean[] {false, true}) for (int s : new int[] {1, 3, 10}) one(s, kafka);
    }
}
