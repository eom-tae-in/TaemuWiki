package ch51;

import static lab.Lab.*;

import io.lettuce.core.*;
import java.util.*;
import java.util.concurrent.Future;
import lab.*;
import org.apache.kafka.clients.producer.*;

/** 반납 10만 건을 지우지 않고 가지고 있으면, 어디에 얼마나 차지하나요? */
public class KeepCost {
    static final int N = 100_000;
    static String body(int i) { return Returns.body("E" + i, "A", "R" + i); }

    public static void main(String[] args) throws Exception {
        say("반납 사건 한 건은 %d바이트예요.", body(50_000).getBytes().length);
        say("%s%s%s", wide("반납 %,d건 보관".formatted(N), 22), wide("차지한 곳", 14), "크기");
        try (var pg = new Pg("keep"); var db = pg.open()) {
            pg.run("CREATE TABLE job (seq bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, body text)");
            db.setAutoCommit(false); try (var s = db.prepareStatement("INSERT INTO job(body) VALUES (?)")) { for (int i = 0; i < N; i++) { s.setString(1, body(i)); s.addBatch(); } s.executeBatch(); } db.commit();
            say("%s%s%.1fMB", wide("DB 표", 22), wide("디스크", 14), pg.number("SELECT pg_total_relation_size('job')") / 1e6);
        }
        var client = RedisClient.create(System.getenv("REDIS"));
        try (var c = client.connect()) {
            long before = used(c.sync().info("memory")); String key = "keep-" + System.nanoTime(); var a = c.async(); var wait = new ArrayList<RedisFuture<String>>();
            for (int i = 0; i < N; i++) { wait.add(a.xadd(key, "body", body(i))); if (wait.size() == 1000) { for (var f : wait) f.get(); wait.clear(); } }
            say("%s%s%.1fMB", wide("Redis Streams", 22), wide("메모리", 14), (used(c.sync().info("memory")) - before) / 1e6); c.sync().del(key);
        } finally { client.shutdown(); }
        for (String zip : List.of("none", "lz4")) {
            String topic = topic("keep", 3);
            try (var p = producer("compression.type", zip, "linger.ms", 20)) { var sent = new ArrayList<Future<RecordMetadata>>(); for (int i = 0; i < N; i++) sent.add(p.send(new ProducerRecord<>(topic, "A:R" + i, body(i)))); for (var s : sent) s.get(); }
            say("%s%s%.1fMB", wide(zip.equals("none") ? "Kafka, 압축 안 함" : "Kafka, lz4로 압축", 22), wide("디스크", 14), MoreServices.bytes(topic) / 1e6);
        }
    }
    static long used(String info) { return Long.parseLong(info.lines().filter(l -> l.startsWith("used_memory:")).findFirst().orElseThrow().substring(12).trim()); }
}
