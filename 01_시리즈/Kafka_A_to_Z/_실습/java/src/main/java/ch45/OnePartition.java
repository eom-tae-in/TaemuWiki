package ch45;

import static lab.Lab.*;

import java.sql.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import lab.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;

/** 파티션 하나가 견디는 양을 단계마다 재요. 가장 느린 단계가 파티션 수를 정해요. */
public class OnePartition {
    static final int BYTES = 400;

    static void row(String what, long n, long from) {
        double sec = (System.nanoTime() - from) / 1e9, rate = n / sec;
        say("%s%s%s", wide(what, 36), wide("%,.0f건/초".formatted(rate), 16), "%,.0f개".formatted(Math.ceil(1000 / rate)));
    }

    public static void main(String[] args) throws Exception {
        String topic = topic("one", 1), pay = topic("pay", 1); String body = "x".repeat(BYTES);
        try (var p = producer("linger.ms", 5, "batch.size", 65536)) { for (int i = 0; i < 300_000; i++) p.send(new ProducerRecord<>(topic, 0, "A:R" + i, body)); }      // 몸풀기
        long base = end(topic, 0); int n = 1_000_000;
        say("%s%s%s", wide("파티션 하나, 스레드 하나로", 36), wide("견디는 양", 16), "초마다 1,000건이면 필요한 파티션");
        long t = System.nanoTime();
        try (var p = producer("linger.ms", 5, "batch.size", 65536)) { for (int i = 0; i < n; i++) p.send(new ProducerRecord<>(topic, 0, "A:R" + i, body)); }
        row("보내기", n, t);
        try (var c = consumer(null)) {
            var tp = new TopicPartition(topic, 0); c.assign(List.of(tp)); c.seek(tp, 0); while (c.position(tp) < base) c.poll(Duration.ofMillis(200));       // 몸풀기
            long got = base + n - c.position(tp); t = System.nanoTime(); while (c.position(tp) < base + n) c.poll(Duration.ofMillis(200));
            row("읽기만", got, t);
        }
        int m = 6000;
        try (var p = producer("linger.ms", 5); var pg = new Pg("one", "rewards")) {
            for (int i = 0; i < 3 * m; i++) p.send(new ProducerRecord<>(pay, 0, "A:R" + i, "E" + i + ",200")); p.flush();
            try (var c = consumer(null); var db = pg.open()) {
                var tp = new TopicPartition(pay, 0); c.assign(List.of(tp)); c.seek(tp, 0); db.setAutoCommit(false); var it = take(c, 3 * m).iterator();
                for (int i = 0; i < m; i++) { Rewards.apply(db, Rewards.Event.of(it.next())); db.commit(); }                                  // 몸풀기
                t = System.nanoTime(); for (int i = 0; i < m; i++) { Rewards.apply(db, Rewards.Event.of(it.next())); db.commit(); }
                row("DB에 지급, 한 건마다 커밋", m, t);
                t = System.nanoTime(); for (int i = 0; i < m; i++) { Rewards.apply(db, Rewards.Event.of(it.next())); if (i % 100 == 99) db.commit(); }
                row("DB에 지급, 100건마다 커밋", m, t);
            }
        }
        t = System.nanoTime(); for (int i = 0; i < 100; i++) Thread.sleep(20);
        row("한 건마다 20ms 걸리는 바깥 호출", 100, t);
    }
}
