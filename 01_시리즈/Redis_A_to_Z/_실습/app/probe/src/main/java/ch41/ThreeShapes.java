package ch41;

import ch40.*;
import com.github.benmanes.caffeine.cache.*;
import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static lab.Lab.*;

/** 원본만, Redis 하나, L1과 Redis. 같은 요청을 처음 켤 때, 평소, Redis가 죽은 동안, 다시 켠 직후로 나눠 재요. */
public class ThreeShapes {
    static final int STATIONS = 2_000, PER_SECOND = 1_500, SECONDS = 3;
    static final AtomicInteger queries = new AtomicInteger();

    // #region shapes
    interface Shape { String read(int id); }

    static Shape onlyDb(Db db) { return id -> fromDb(db, id); }

    static Shape withRedis(Db db, RedisCommands<String, String> redis) {
        return id -> {
            String k = "lab05:{A:S" + id + "}:rides", v = null;
            try { v = redis.get(k); } catch (RedisException down) { /* 원본으로 */ }
            if (v != null) return v;
            v = fromDb(db, id);
            try { redis.setex(k, 60, v); } catch (RedisException down) { /* 못 담아도 답은 해요 */ }
            return v;
        };
    }
    static Shape withBoth(Shape redis) {
        LoadingCache<Integer, String> l1 = Caffeine.newBuilder().maximumSize(500)
                .expireAfterWrite(Duration.ofSeconds(1)).build(redis::read);
        return l1::get;
    }
    // #endregion
    static String fromDb(Db db, int id) {
        queries.incrementAndGet();
        return db.one("SELECT COUNT(*), AVG(minutes) FROM ride WHERE station_id = ?", id);
    }

    static void phase(String name, Shape shape, Random r) throws Exception {
        int n = PER_SECOND * SECONDS; int[] ids = MoreMemory.popular(n, STATIONS, r); long[] took = new long[n];
        var wrong = new AtomicInteger(); queries.set(0); var done = new CountDownLatch(n); long start = System.nanoTime();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < n; i++) {
                int me = i; long due = start + i * (1_000_000_000L / PER_SECOND);
                for (long left; (left = due - System.nanoTime()) > 0; ) if (left > 200_000) Thread.sleep(0, 100_000); else Thread.onSpinWait();
                pool.submit(() -> { try { shape.read(ids[me]); } catch (RuntimeException e) { wrong.incrementAndGet(); } finally { took[me] = System.nanoTime() - due; done.countDown(); } });
            }
            done.await();
        }
        if (!name.isEmpty()) say("   %s p50 %5.2fms  p95 %5.2fms  p99 %5.2fms  오류 %d  DB 조회 %,5d", pad(name, 14), Times.at(50, took), Times.at(95, took), Times.at(99, took), wrong.get(), queries.get());
    }

    public static void main(String[] args) throws Exception {
        try (var box = new Box(1); var db = Db.mysql("rd41b", 10)) {
            db.run("CREATE TABLE ride (id INT PRIMARY KEY AUTO_INCREMENT, station_id INT, minutes INT, memo CHAR(60), KEY (station_id));\n"
                    + "INSERT INTO ride (station_id, minutes, memo) WITH RECURSIVE n AS (SELECT /*+ SET_VAR(cte_max_recursion_depth=1000000) */ 0 i UNION ALL SELECT i + 1 FROM n WHERE i < 599999) SELECT i % 2000, i % 90, 'x' FROM n;\nANALYZE TABLE ride");
            int port = box.ports[0]; box.redis(port);
            var client = RedisClient.create(RedisURI.builder().withHost("127.0.0.1").withPort(port).withTimeout(Duration.ofMillis(100)).build());
            client.setOptions(ClientOptions.builder().disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS).socketOptions(SocketOptions.builder().connectTimeout(Duration.ofMillis(100)).build()).build());
            var redis = client.connect().sync();
            for (var warm : List.of(onlyDb(db), withRedis(db, redis), withBoth(withRedis(db, redis)))) phase("", warm, new Random(1));   // 몸풀기
            for (int s = 0; s < 3; s++) {
                Shape shape = s == 0 ? onlyDb(db) : s == 1 ? withRedis(db, redis) : withBoth(withRedis(db, redis));
                say(s == 0 ? "원본만" : s == 1 ? "Redis 하나" : "L1과 Redis"); var r = new Random(41); redis.flushall();
                phase("처음 켰을 때", shape, r); phase("평소", shape, r);
                if (s == 0) continue;
                box.signal(port, "KILL"); pause(300); phase("Redis가 죽음", shape, r);
                box.redis(port); Box.waitFor(() -> { try { redis.ping(); return true; } catch (RedisException e) { return false; } }, "다시 붙어요"); phase("다시 켠 직후", shape, r);
            }
            client.shutdown(0, 0, TimeUnit.SECONDS);
        }
    }
}
