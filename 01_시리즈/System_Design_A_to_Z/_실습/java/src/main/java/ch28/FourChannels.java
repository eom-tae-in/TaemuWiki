package ch28;

import static lab.Lab.*;

import io.lettuce.core.*;
import io.lettuce.core.pubsub.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.*;

/** 같은 열 건을 네 가지 통로로 보내요. 받는 쪽은 4, 5, 6번이 올 때 꺼져 있었고, 7번을 처리하다 죽었어요. */
public class FourChannels {
    static final List<Integer> TEN = List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
    static void show(String name, List<Integer> done, String second, String again) {
        var lost = TEN.stream().filter(n -> !done.contains(n)).toList();
        say("%-22s %-26s %-16s %s", name, lost.isEmpty() ? "없음" : lost + " 잃음", second, again);
    }

    static void pubsub(RedisClient redis) throws Exception {
        var got = new CopyOnWriteArrayList<Integer>(); var other = new CopyOnWriteArrayList<Integer>();
        var a = redis.connectPubSub(); var b = redis.connectPubSub(); var send = redis.connect().sync();
        a.addListener(new RedisPubSubAdapter<>() { public void message(String ch, String m) { got.add(Integer.parseInt(m)); } });
        b.addListener(new RedisPubSubAdapter<>() { public void message(String ch, String m) { other.add(Integer.parseInt(m)); } });
        a.sync().subscribe("rides"); b.sync().subscribe("rides");
        for (int n : TEN) {
            if (n == 4) a.sync().unsubscribe("rides");                    // 꺼짐
            if (n == 7) a.sync().subscribe("rides");
            send.publish("rides", "" + n); Thread.sleep(5);
        }
        Thread.sleep(100); got.remove(Integer.valueOf(7));                // 받아 놓고 처리하다 죽었어요. 돌려줄 곳이 없어요
        show("Redis Pub/Sub", got, "저마다 " + other.size() + "건", "못 해요");
    }

    static void list(RedisClient redis) {
        var r = redis.connect().sync(); r.del("jobs"); var done = new ArrayList<Integer>();
        for (int n : TEN) r.lpush("jobs", "" + n);                        // 꺼져 있어도 목록에 쌓여요
        for (String m; (m = r.rpop("jobs")) != null; ) if (!m.equals("7")) done.add(Integer.parseInt(m));   // 7은 꺼낸 뒤에 죽었어요
        for (int n : TEN) r.lpush("jobs", "" + n); var r2 = redis.connect().sync(); int mine = 0, other = 0;    // 이번에는 둘이 번갈아 꺼내요
        while (r.rpop("jobs") != null) { mine++; if (r2.rpop("jobs") != null) other++; }
        show("Redis List", done, "나눠서 %d+%d건".formatted(mine, other), "못 해요");
    }

    static void table() throws Exception {
        try (var c = open()) {
            script(c, "DROP TABLE IF EXISTS jobs; CREATE TABLE jobs(id int PRIMARY KEY, done_at timestamptz); INSERT INTO jobs SELECT g FROM generate_series(1, 10) g");
            var done = new ArrayList<Integer>(); boolean[] died = {false}; c.setAutoCommit(false);
            // #region table
            while (true) {
                var row = rows(c, """
                    SELECT id FROM jobs WHERE done_at IS NULL
                     ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED""");
                if (row.isEmpty()) break;
                int job = Integer.parseInt(row.getFirst());
                if (job == 7 && !died[0]) { died[0] = true; c.rollback(); continue; }   // 죽으면 되돌아가요
                write(c, "UPDATE jobs SET done_at = now() WHERE id = ?", job);
                c.commit(); done.add(job);                       // 일과 "끝냄"을 함께 커밋
            }
            // #endregion
            write(c, "UPDATE jobs SET done_at = NULL"); c.commit(); int mine = 0, other = 0;                          // 표시를 지우고 둘이 함께 맡아요
            try (var d = open()) { d.setAutoCommit(false); String take = "UPDATE jobs SET done_at = now() WHERE id = (SELECT id FROM jobs WHERE done_at IS NULL ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED)";
                for (int i = 0; i < 6; i++) { mine += write(c, take); other += write(d, take); c.commit(); d.commit(); } }
            show("DB 작업표", done, "나눠서 %d+%d건".formatted(mine, other), "표시를 지우면");
        }
    }

    static void kafkaLog() throws Exception {
        var base = Map.<String, Object>of("bootstrap.servers", kafka());
        try (var admin = Admin.create(base)) { admin.createTopics(List.of(new NewTopic("ch28", 1, (short) 1))).all().get(); }
        try (var p = new KafkaProducer<>(base, new StringSerializer(), new StringSerializer())) { for (int n : TEN) p.send(new ProducerRecord<>("ch28", "" + n)).get(); }
        var done = new LinkedHashSet<Integer>();
        read("보상", 7, done); read("보상", 0, done);                        // 7에서 죽고, 새로 켠 것이 이어서
        var stats = new LinkedHashSet<Integer>(); read("통계", 0, stats); var again = new LinkedHashSet<Integer>(); read("통계 새 판", 0, again);
        show("Kafka", List.copyOf(done), "저마다 " + stats.size() + "건", "처음부터 " + again.size() + "건");
    }
    static void read(String group, int dieAt, Set<Integer> done) {
        var set = Map.<String, Object>of("bootstrap.servers", kafka(), "group.id", "ch28-" + group, "enable.auto.commit", "false", "auto.offset.reset", "earliest", "max.poll.records", "1");
        try (var c = new KafkaConsumer<>(set, new StringDeserializer(), new StringDeserializer())) {
            c.subscribe(List.of("ch28")); int empty = 0;
            while (empty < (done.isEmpty() ? 30 : 5)) {
                var some = c.poll(Duration.ofMillis(200)); if (some.isEmpty()) { empty++; continue; } empty = 0;
                for (var r : some) { int n = Integer.parseInt(r.value()); if (n == dieAt) return; done.add(n); c.commitSync(); if (n == 10) return; }
            }
        }
    }
    public static void main(String[] a) throws Exception {
        say("%-22s %-22s %-14s %s", "통로", "꺼졌거나 죽었을 때", "받는 쪽이 둘이면", "처음부터 다시");
        var redis = RedisClient.create("redis://127.0.0.1:" + redisPort()); pubsub(redis); list(redis); table(); kafkaLog(); System.exit(0);
    }
}
