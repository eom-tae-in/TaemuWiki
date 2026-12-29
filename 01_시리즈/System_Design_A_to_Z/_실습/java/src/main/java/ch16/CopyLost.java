package ch16;

import static lab.Lab.*;

import io.lettuce.core.RedisClient;
import io.lettuce.core.api.sync.RedisCommands;
import java.util.*;

/** Redis가 비워졌을 때. 다시 만들 수 있는 복사본과, 거기에만 있던 원본은 어떻게 달라지나요? */
public class CopyLost {
    // #region rebuild
    static int rebuild(RedisCommands<String, String> redis) throws Exception {
        int n = 0;
        try (var c = open()) {                                    // 원본에서 다시 세요
            for (var row : rows(c, """
                    SELECT station, count(*) FILTER (WHERE held_by IS NULL)
                      FROM stock_bikes GROUP BY station""")) {
                var cell = row.split(" \\| ");
                redis.set("map:" + cell[0], cell[1]); n++;
            }
        }
        return n;
    }
    // #endregion
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            script(c, """
                DROP TABLE IF EXISTS stock_bikes; CREATE TABLE stock_bikes(id int PRIMARY KEY, station int, held_by bigint);
                INSERT INTO stock_bikes SELECT g, 1 + g % 300, CASE WHEN g % 4 = 0 THEN g END FROM generate_series(1, 3000) g""");
        }
        var redis = RedisClient.create("redis://127.0.0.1:" + redisPort()).connect().sync();
        redis.flushall(); rebuild(redis);
        for (int i = 0; i < 100; i++) redis.set("like:U" + i, "B" + i);        // 찜은 Redis에만 적었어요
        say("[평소]       지도 %d곳, 찜 %d명", redis.keys("map:*").size(), redis.keys("like:*").size());
        redis.flushall();                                                      // 서버가 새것으로 바뀜
        say("[비워진 뒤]   지도 %d곳, 찜 %d명", redis.keys("map:*").size(), redis.keys("like:*").size());
        long t = System.nanoTime(); int n = rebuild(redis);
        say("[다시 만들기]  지도 %d곳 (%dms), 찜은 다시 만들 곳이 없음", n, (System.nanoTime() - t) / 1_000_000);
        System.exit(0);
    }
}
