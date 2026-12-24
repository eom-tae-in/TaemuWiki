package ch44;

import static lab.Lab.*;

import com.zaxxer.hikari.*;
import java.sql.Connection;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import lab.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;

/** G04: 반납이 초마다 200건씩 들어와요. DB를 15초 동안 느리게 했다가 되돌리고, 밀린 일이 모두 풀릴 때까지 한 화면으로 지켜봐요. */
public class SlowDown {
    static final int RATE = 200, PARTITIONS = 6, POOL = 4;          // 소비자 6명이 DB 연결 4개를 나눠 써요
    static volatile double work = 0.010;                            // 지급 한 건에 DB가 쓰는 시간(초)
    static final AtomicInteger done = new AtomicInteger(), dead = new AtomicInteger();
    static final LongAdder waited = new LongAdder(), borrowed = new LongAdder();   // 연결을 기다린 시간의 합, 빌린 횟수
    static final Queue<long[]> took = new ConcurrentLinkedQueue<>();     // {반납한 때, 지급까지 걸린 시간}

    // #region work
    static void pay(HikariDataSource pool, Rewards.Event e) throws Exception {
        long t = System.nanoTime();
        try (Connection db = pool.getConnection()) {                // 빈 연결이 없으면 여기서 기다려요
            waited.add(System.nanoTime() - t); borrowed.increment();
            db.setAutoCommit(false);
            Pg.rows(db, "SELECT pg_sleep(?)", work);                // DB가 일하는 시간을 흉내 내요
            Rewards.apply(db, e);
            db.commit();
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String topic = topic("slow", PARTITIONS), dlt = exact(topic + "-dlt", 1), group = group("rewards");
        try (var pg = new Pg("slow", "returns", "rewards")) {
            pg.run("CREATE TABLE returned(ride_id text PRIMARY KEY, at timestamptz DEFAULT now())");       // 원본의 반납
            var config = new HikariConfig(); config.setJdbcUrl(Pg.URL + "&currentSchema=" + pg.schema); config.setMaximumPoolSize(POOL);
            var stop = new AtomicBoolean(); var sent = new AtomicInteger(); var threads = new ArrayList<Thread>();
            try (var pool = new HikariDataSource(config); var p = producer("linger.ms", 0); var watch = new Watch()) {
                for (int m = 0; m < PARTITIONS; m++) {
                    int mine = m;
                    var t = new Thread(() -> {
                        try (var c = consumer(group, "max.poll.records", 50)) {
                            var tp = new TopicPartition(topic, mine); c.assign(List.of(tp)); c.commitSync(Map.of(tp, new OffsetAndMetadata(0))); c.seek(tp, 0);
                            while (!stop.get()) for (var r : c.poll(Duration.ofMillis(100))) {
                                var e = Rewards.Event.of(r);
                                if (e.points() < 0) { p.send(new ProducerRecord<>(dlt, r.key(), r.value())); dead.incrementAndGet(); }      // 말이 안 되는 점수는 격리해요
                                else { pay(pool, e); done.incrementAndGet(); took.add(new long[] {r.timestamp(), System.currentTimeMillis() - r.timestamp()}); }
                                c.commitSync(Map.of(tp, new OffsetAndMetadata(r.offset() + 1)));
                            }
                        } catch (Exception e) { e.printStackTrace(); }
                    });
                    t.start(); threads.add(t);
                }
                Thread.sleep(1500);
                var load = new Thread(() -> {                       // 0.1초마다 20건. 앞의 것이 느려도 기다리지 않아요
                    try (var db = pg.open()) {
                        long next = System.nanoTime();
                        for (int n = 0; !stop.get(); ) {
                            for (int i = 0; i < RATE / 10; i++) {
                                n++; Pg.run(db, "INSERT INTO returned VALUES (?)", "R" + n);
                                p.send(new ProducerRecord<>(topic, n % PARTITIONS, "A:R" + n, "E" + n + "," + (n % 200 == 0 ? -1 : 200))); sent.incrementAndGet();
                            }
                            next += 100_000_000L; Thread.sleep(Math.max(0, (next - System.nanoTime()) / 1_000_000));
                        }
                    } catch (Exception e) { e.printStackTrace(); }
                });
                load.start(); long t0 = System.currentTimeMillis();
                say("%s%s%s%s%s%s%s%s", wide("초", 6), wide("유입/초", 9), wide("완료/초", 9), wide("밀림 합", 9), wide("가장 밀린 파티션", 18), wide("가장 오래된 것", 16), wide("연결 기다림", 13), "격리");
                int s0 = 0, d0 = 0; long at0 = t0, cured = 0, peak = 0; double drained = 0; long[] marks = new long[2];
                for (int sec = 3; sec <= 90; sec += 3) {
                    Thread.sleep(Math.max(0, t0 + sec * 1000L - System.currentTimeMillis()));
                    var rows = watch.look(group, topic); long now = System.currentTimeMillis(); double span = (now - at0) / 1000.0;
                    int s = sent.get(), d = done.get() + dead.get(); long lag = rows.stream().mapToLong(Watch.Row::lag).sum(); var worst = rows.stream().max(Comparator.comparing(Watch.Row::lag)).get();
                    double oldest = rows.stream().mapToLong(Watch.Row::age).max().orElse(0) / 1000.0;
                    say("%s%s%s%s%s%s%s%d%s", wide(sec, 6), wide("%.0f".formatted((s - s0) / span), 9), wide("%.0f".formatted((d - d0) / span), 9), wide("%,d".formatted(lag), 9), wide(worst.lag() == 0 ? "-" : worst.partition() + "번 " + worst.lag(), 18), wide("%.1f초".formatted(oldest), 16), wide("%.0fms".formatted(waited.sumThenReset() / 1e6 / Math.max(1, borrowed.sumThenReset())), 13), dead.get(),
                            sec == 9 ? "   ← DB를 느리게" : sec == 24 ? "   ← 되돌림" : "");
                    s0 = s; d0 = d; at0 = now;
                    if (sec == 9) { work = 0.045; marks[0] = now; }
                    if (sec == 24) { work = 0.010; marks[1] = now; peak = lag; }
                    if (sec == 30) drained = (peak - lag) / ((now - marks[1]) / 1000.0);          // 되돌린 뒤 6초 동안 초마다 줄어든 양
                    if (sec > 24 && lag < RATE / 10) { cured = now; break; }
                }
                say("%n되돌릴 때 밀린 양 %,d건 ÷ 초마다 줄어든 %.0f건 = 예상 %.0f초, 실제 %.0f초", peak, drained, peak / drained, (cured - marks[1]) / 1000.0);
                Thread.sleep(3000); stop.set(true); load.join();
                await(10, "남은 것", () -> done.get() + dead.get() >= sent.get() || threads.stream().noneMatch(Thread::isAlive)); for (var t : threads) t.join();
                percent("평소(느려지기 전)", t0, marks[0] - 1000); percent("느린 15초 동안 반납", marks[0], marks[1]); percent("되돌린 뒤 5초 동안 반납", marks[1], marks[1] + 5000);
                long back = pg.number("SELECT count(*) FROM returned"), paid = pg.number("SELECT count(*) FROM payout"), in = watch.look(group, topic).stream().mapToLong(Watch.Row::lag).sum();
                say("끝난 뒤: 반납 %,d건 - 지급 %,d건 = %d건 → 밀린 것 %d건 + 격리 %d건 + 모르는 것 %d건", back, paid, back - paid, in, end(dlt, 0), back - paid - in - end(dlt, 0));
            }
        }
    }

    static void percent(String when, long from, long to) {
        var v = took.stream().filter(x -> x[0] >= from && x[0] < to).mapToLong(x -> x[1]).sorted().toArray();
        say("%s 반납에서 지급까지  p50 %.2f초  p95 %.2f초  p99 %.2f초", wide(when, 26), v[v.length / 2] / 1000.0, v[(int) (v.length * 0.95)] / 1000.0, v[(int) (v.length * 0.99)] / 1000.0);
    }
}
