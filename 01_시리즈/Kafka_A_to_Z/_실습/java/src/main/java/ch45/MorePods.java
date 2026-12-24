package ch45;

import static lab.Lab.*;

import com.zaxxer.hikari.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import lab.*;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 파티션 6개를 서버 1, 3, 6대가 나눠 읽어요. 서버를 두 배로 늘려도 처리량은 그대로인데 DB 연결은 두 배가 돼요. */
public class MorePods {
    static final int PARTITIONS = 6, POOL = 10;

    static void run(int pods, int hands, Pg pg) throws Exception {
        String topic = topic("pods", PARTITIONS), group = group("rewards"); var stop = new AtomicBoolean(); var done = new AtomicInteger();
        try (var p = producer("linger.ms", 5)) { for (int i = 0; i < 12_000; i++) p.send(new ProducerRecord<>(topic, i % PARTITIONS, "A:R" + i, "E" + i)); }
        var pools = new ArrayList<HikariDataSource>(); var threads = new ArrayList<Thread>(); var holds = new ConcurrentHashMap<String, Integer>();
        for (int s = 0; s < pods; s++) {
            var config = new HikariConfig(); config.setJdbcUrl(Pg.URL + "&ApplicationName=pods"); config.setMaximumPoolSize(POOL); var pool = new HikariDataSource(config); pools.add(pool);
            for (int k = 0; k < 2; k++) {                          // 서버마다 소비자 2명
                String name = s + "-" + k;
                var t = new Thread(() -> {
                    try (var c = consumer(group, "max.poll.records", 30); var crew = Executors.newFixedThreadPool(hands)) {
                        c.subscribe(List.of(topic));
                        while (!stop.get()) {
                            var work = new ArrayList<Future<?>>(); var batch = c.poll(Duration.ofMillis(100)); holds.put(name, c.assignment().size());
                            // #region hands
                            for (var r : batch) work.add(crew.submit(() -> {       // 대여마다 다른 키라 함께 해도 돼요
                                try (var db = pool.getConnection()) { Pg.rows(db, "SELECT pg_sleep(0.02)"); }
                                done.incrementAndGet(); return null;
                            }));
                            for (var w : work) w.get();                            // 묶음이 모두 끝나야 위치를 저장해요
                            if (!batch.isEmpty()) c.commitSync();
                            // #endregion
                        }
                    } catch (Exception e) { e.printStackTrace(); }
                });
                t.start(); threads.add(t);
            }
        }
        await(40, "파티션 나누기", () -> holds.values().stream().mapToInt(i -> i).sum() == PARTITIONS && holds.size() == pods * 2); Thread.sleep(1500);
        int from = done.get(); long t0 = System.nanoTime(); Thread.sleep(5000); double rate = (done.get() - from) / ((System.nanoTime() - t0) / 1e9);
        long open = pg.number("SELECT count(*) FROM pg_stat_activity WHERE application_name = 'pods'"), idle = holds.values().stream().filter(n -> n == 0).count();
        say("%s%s%s%s%s", wide(pods + "대" + (hands > 1 ? ", 일꾼 " + hands + "명씩" : ""), 20), wide(pods * 2 + "명", 10), wide(idle + "명", 12), wide(open + "개", 16), "%.0f건/초".formatted(rate));
        stop.set(true); for (var t : threads) t.join(); pools.forEach(HikariDataSource::close);
    }

    public static void main(String[] args) throws Exception {
        try (var pg = new Pg("pods")) {
            say("%s%s%s%s%s", wide("서버", 20), wide("소비자", 10), wide("노는 소비자", 12), wide("열린 DB 연결", 16), "끝낸 양");
            for (int pods : new int[] {1, 3, 6}) run(pods, 1, pg);
            run(3, 4, pg);
        }
    }
}
