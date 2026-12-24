package ch51;

import static lab.Lab.*;

import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import lab.*;
import org.apache.kafka.clients.producer.*;

/** 같은 요구를 네 방법으로 풀어요. 반납은 초마다 200건, 보상은 중간에 3초 꺼져요. 나중에 알림 서비스가 새로 와요. */
public class FourTools {
    static final int RATE = 200, SECONDS = 9, N = RATE * SECONDS;
    /** 서비스 하나. on이 거짓이면 꺼져 있는 거예요. */
    static class Service {
        final String name; final AtomicBoolean on = new AtomicBoolean(true); final Pg pg; java.sql.Connection db;
        Service(String name, Pg pg) throws Exception { this.name = name; this.pg = pg; db = pg.open(); }
        /** 하는 일은 모두 같아요. 자기 표에 한 번만 적어요. */
        void done(String ride) throws Exception {
            if (!on.get()) throw new IllegalStateException("꺼져 있어요");
            Pg.run(db, "INSERT INTO done(service, ride_id) VALUES (?, ?) ON CONFLICT DO NOTHING", name, ride);
        }
    }
    interface Tool extends AutoCloseable {
        default void inReturn(java.sql.Connection db, String ride) throws Exception { Returns.put(db, "returns", "E" + ride, "A:" + ride, ride); }
        default void afterReturn(String ride) throws Exception { }
        void serve(Service s, BooleanSupplier stop) throws Exception;
        default void close() throws Exception { }
    }
    interface BooleanSupplier { boolean yes(); }

    // ---- 1. 직접 부르기 ----
    record Direct(List<Service> all) implements Tool {
        public void inReturn(java.sql.Connection db, String ride) { }
        // #region direct
        public void afterReturn(String ride) {
            for (var s : all) try { s.done(ride); } catch (Exception lost) { }
        }
        // #endregion
        public void serve(Service s, BooleanSupplier stop) throws Exception { while (!stop.yes()) Thread.sleep(20); }
    }

    // ---- 2. DB 작업 테이블 ----
    record JobTable(Pg pg) implements Tool {
        // #region job
        public void inReturn(java.sql.Connection db, String ride) throws Exception {
            for (String who : List.of("보상", "통계"))          // 받을 서비스를 알아야 해요
                Pg.run(db, "INSERT INTO job(service, ride_id) VALUES (?, ?)", who, ride);
        }
        public void serve(Service s, BooleanSupplier stop) throws Exception {
            while (!stop.yes()) {
                int did = 0;
                if (s.on.get()) try { did = pg.tx(db -> take(db, s)); }
                catch (IllegalStateException off) { }              // 꺼낸 것이 그대로 남아요
                if (did == 0) Thread.sleep(20);
            }
        }
        int take(java.sql.Connection db, Service s) throws Exception {
            var mine = Pg.rows(db, """
                SELECT seq || ' ' || ride_id FROM job WHERE service = ?
                ORDER BY seq LIMIT 50 FOR UPDATE SKIP LOCKED""", s.name);
            for (String row : mine) {
                s.done(row.split(" ")[1]);
                Pg.run(db, "DELETE FROM job WHERE seq = " + row.split(" ")[0]);
            }
            return mine.size();
        }
        // #endregion
    }

    /** 편지함에서 꺼내 나르는 릴레이. Redis와 Kafka가 함께 써요. */
    static Thread relay(Pg pg, Send send) {
        var t = new Thread(() -> {
            try (var db = pg.open()) {
                while (!Thread.currentThread().isInterrupted()) {
                    var letters = Pg.rows(db, "SELECT seq || ' ' || body FROM outbox WHERE sent_at IS NULL ORDER BY seq LIMIT 200");
                    if (letters.isEmpty()) { Thread.sleep(20); continue; }
                    send.all(letters.stream().map(l -> l.split(" ")[1]).toList());
                    Pg.run(db, "UPDATE outbox SET sent_at = now() WHERE seq = ANY (?)", (Object) letters.stream().map(l -> Long.valueOf(l.split(" ")[0])).toArray(Long[]::new));
                }
            } catch (InterruptedException e) { } catch (Exception e) { e.printStackTrace(); }
        });
        t.start(); return t;
    }
    interface Send { void all(List<String> rides) throws Exception; }

    // ---- 3. Redis Streams ----
    static class Streams implements Tool {
        final RedisClient client = RedisClient.create(System.getenv("REDIS")); final String key = "returns-" + System.nanoTime(); final Thread relay;
        Streams(Pg pg) { var to = client.connect().sync(); relay = relay(pg, rides -> { for (String r : rides) to.xadd(key, "ride", r); }); }
        // #region streams
        public void serve(Service s, BooleanSupplier stop) throws Exception {
            RedisCommands<String, String> redis = client.connect().sync();
            try { redis.xgroupCreate(XReadArgs.StreamOffset.from(key, "0"), s.name,
                    XGroupCreateArgs.Builder.mkstream()); }
            catch (RedisBusyException already) { }
            var me = Consumer.from(s.name, "server-1"); boolean mine = true;
            while (!stop.yes()) {
                if (!s.on.get()) { Thread.sleep(20); mine = true; continue; }
                var from = mine ? XReadArgs.StreamOffset.from(key, "0")   // 받고 못 끝낸 것
                                : XReadArgs.StreamOffset.lastConsumed(key);
                var batch = redis.xreadgroup(me,
                        XReadArgs.Builder.count(50).block(100), from);
                if (batch.isEmpty()) mine = false;
                for (var m : batch) {
                    try { s.done(m.getBody().get("ride")); }
                    catch (IllegalStateException off) { mine = true; break; }
                    redis.xack(key, s.name, m.getId());
                }
            }
        }
        // #endregion
        public void close() throws Exception { relay.interrupt(); relay.join(); client.shutdown(Duration.ZERO, Duration.ofSeconds(2)); }
    }

    // ---- 4. Kafka ----
    static class Topic implements Tool {
        final String topic = topic("tools", 3), tail = group("t"); final KafkaProducer<String, String> p = producer("linger.ms", 0); final Thread relay;
        Topic(Pg pg) throws Exception { relay = relay(pg, rides -> { var sent = new ArrayList<Future<RecordMetadata>>(); for (String r : rides) sent.add(p.send(new ProducerRecord<>(topic, "A:" + r, r))); for (var s : sent) s.get(); }); }
        // #region kafka
        public void serve(Service s, BooleanSupplier stop) throws Exception {
            while (!stop.yes()) {
                if (!s.on.get()) { Thread.sleep(20); continue; }
                try (var c = consumer(s.name + tail, "max.poll.records", 50)) {
                    c.subscribe(List.of(topic));
                    while (!stop.yes() && s.on.get()) {
                        var batch = c.poll(Duration.ofMillis(100));
                        for (var r : batch) s.done(r.value());
                        if (!batch.isEmpty()) c.commitSync();
                    }
                } catch (IllegalStateException off) { }           // 저장한 위치부터 다시
            }
        }
        // #endregion
        public void close() throws Exception { relay.interrupt(); relay.join(); p.close(); }
    }

    interface Make { Tool make(Pg pg, List<Service> all) throws Exception; }
    static void run(String name, Make make) throws Exception {
        try (var pg = new Pg("tools", "returns")) {
            pg.run("CREATE TABLE done (service text, ride_id text, at timestamptz DEFAULT clock_timestamp(), PRIMARY KEY (service, ride_id))");
            pg.run("CREATE TABLE job (seq bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, service text, ride_id text)"); pg.run("CREATE INDEX ON job (service, seq)");
            Service reward = new Service("보상", pg), stats = new Service("통계", pg), late = new Service("알림", pg); var stop = new AtomicBoolean(); var crew = new ArrayList<Thread>();
            try (var tool = make.make(pg, List.of(reward, stats))) {
                for (var s : List.of(reward, stats)) crew.add(go(tool, s, stop));
                Thread.sleep(1500); long t0 = System.nanoTime(); long statsWhile = 0;
                try (var db = pg.open()) {
                    db.setAutoCommit(false);
                    for (int i = 0; i < N; i++) {
                        long due = t0 + i * 1_000_000_000L / RATE; if (due > System.nanoTime()) Thread.sleep(Math.max(0, (due - System.nanoTime()) / 1_000_000));
                        if (i == RATE * 3) reward.on.set(false);
                        if (i == RATE * 6) { statsWhile = pg.number("SELECT count(*) FROM done d JOIN ride r USING (ride_id) WHERE service = '통계' AND substr(ride_id, 2)::int BETWEEN ? AND ?", RATE * 3, RATE * 6 - 40); reward.on.set(true); }
                        String ride = "R" + i;
                        Pg.run(db, "INSERT INTO ride VALUES ('A', ?, 'U1', 'B17', 'RETURNED', clock_timestamp())", ride); tool.inReturn(db, ride); db.commit(); tool.afterReturn(ride);
                    }
                }
                try { await(8, "모두", () -> pg.number("SELECT count(*) FROM done") == 2 * N); } catch (IllegalStateException | TimeoutException lost) { }
                long missing = N - pg.number("SELECT count(*) FROM done WHERE service = '보상'");
                var ms = pg.rows("SELECT percentile_disc(ARRAY[0.5, 0.99]) WITHIN GROUP (ORDER BY extract(epoch FROM d.at - r.returned_at) * 1000) FROM done d JOIN ride r USING (ride_id) WHERE service = '보상' AND substr(ride_id, 2)::int BETWEEN ? AND ?", RATE, RATE * 3 - 50).get(0).replaceAll("[{}]", "").split(",");
                crew.add(go(tool, late, stop)); Thread.sleep(3000); long read = pg.number("SELECT count(*) FROM done WHERE service = '알림'");
                stop.set(true); for (var t : crew) t.join();
                say("%s%s%s%s%s%s", wide(name, 16), wide("%.0fms".formatted(Double.parseDouble(ms[0])), 10), wide("%.0fms".formatted(Double.parseDouble(ms[1])), 10), wide(statsWhile >= RATE * 3 - 45 ? "계속" : "밀림", 16), wide("%,d건".formatted(missing), 12), "%,d건".formatted(read));
            }
        }
    }
    static Thread go(Tool tool, Service s, AtomicBoolean stop) { var t = new Thread(() -> { try { tool.serve(s, stop::get); } catch (Exception e) { e.printStackTrace(); } }); t.start(); return t; }

    public static void main(String[] args) throws Exception {
        say("%s%s%s%s%s%s", wide("반납 %,d건".formatted(N), 16), wide("지급까지", 10), wide("p99", 10), wide("그동안 통계는", 16), wide("빠진 지급", 12), "나중에 온 알림이 읽은 것");
        run("직접 부르기", (pg, all) -> new Direct(all)); run("DB 작업 테이블", (pg, all) -> new JobTable(pg)); run("Redis Streams", (pg, all) -> new Streams(pg)); run("Kafka", (pg, all) -> new Topic(pg));
    }
}
