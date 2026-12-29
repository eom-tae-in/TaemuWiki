package ch43;

import static lab.Lab.*;
import io.lettuce.core.*;
import java.util.*;

/** 이번 달 걸음 순위. 이용자 10만 명, 기록 200만 줄. 1위부터 열 명과 "내 순위"를 물어요. */
public class Rank {
    static double p50(Feed.Work w) throws Exception { var ms = new ArrayList<Double>(); for (int i = 0; i < 9; i++) ms.add(Feed.time(w)); return percentile(ms, 50); }
    public static void main(String[] a) throws Exception {
        var client = RedisClient.create("redis://127.0.0.1:" + redisPort()); var redis = client.connect().sync(); redis.flushall();
        try (var c = open()) {
            script(c, "SET max_parallel_workers_per_gather = 0; SET jit = off; SET work_mem = '64MB'; DROP TABLE IF EXISTS walk, total; CREATE TABLE walk AS SELECT (hashint4(i) & 2147483647) % 100000 AS user_id, (hashint4(i * 7) & 2147483647) % 3000 AS steps FROM generate_series(1, 2000000) i; CREATE TABLE total AS SELECT user_id, sum(steps) AS steps FROM walk GROUP BY user_id; ALTER TABLE total ADD PRIMARY KEY (user_id); CREATE INDEX ON total (steps DESC)");
            for (var t : List.of("walk", "total")) script(c, "VACUUM ANALYZE " + t);
            var part = new ArrayList<ScoredValue<String>>(); try (var s = c.createStatement(); var q = s.executeQuery("SELECT user_id, steps FROM total")) { while (q.next()) part.add(ScoredValue.just(q.getLong(2), "U" + q.getInt(1))); }
            for (int i = 0; i < part.size(); i += 5000) redis.zadd("walk:2026-12", part.subList(i, Math.min(part.size(), i + 5000)).toArray(ScoredValue[]::new));
            double t1 = p50(() -> rows(c, "SELECT user_id FROM walk GROUP BY user_id ORDER BY sum(steps) DESC LIMIT 10")), m1 = p50(() -> one(c, "SELECT count(*) + 1 FROM (SELECT sum(steps) s FROM walk GROUP BY user_id) x WHERE s > (SELECT sum(steps) FROM walk WHERE user_id = 777)"));
            double t2 = p50(() -> rows(c, "SELECT user_id FROM total ORDER BY steps DESC LIMIT 10")), m2 = p50(() -> one(c, "SELECT count(*) + 1 FROM total WHERE steps > (SELECT steps FROM total WHERE user_id = 777)"));
            double t3 = p50(() -> redis.zrevrange("walk:2026-12", 0, 9)), m3 = p50(() -> redis.zrevrank("walk:2026-12", "U777"));
            say("                       첫 열 명      내 순위"); say("기록에서 매번 더하기  %,7.1fms   %,7.1fms", t1, m1); say("사람마다 더해 둔 표   %,7.2fms   %,7.1fms", t2, m2); say("Redis 정렬 집합       %,7.2fms   %,7.2fms", t3, m3);
            say("내 순위가 같나: %b", (long) one(c, "SELECT count(*) + 1 FROM total WHERE steps > (SELECT steps FROM total WHERE user_id = 777)") == redis.zcount("walk:2026-12", Range.from(Range.Boundary.excluding(redis.zscore("walk:2026-12", "U777")), Range.Boundary.unbounded())) + 1);
        } client.shutdown(); System.exit(0);
    }
}
