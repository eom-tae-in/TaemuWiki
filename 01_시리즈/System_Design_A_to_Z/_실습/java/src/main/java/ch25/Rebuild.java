package ch25;

import static lab.Lab.*;

import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;
import java.sql.Connection;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** 캐시를 통째로 다시 채우는 동안에도 자전거 상태는 계속 바뀌어요. 다 채운 뒤 원본과 몇 개나 다른가요? */
public class Rebuild {
    static final int BIKES = 2000;
    // #region plain
    interface Put { void go(RedisCommands<String, String> redis, String id, String version); }

    static final Put OVERWRITE = (redis, id, v) -> redis.set("bike:" + id, v);
    static final Put NEWER_ONLY = (redis, id, v) -> redis.eval("""
        local old = redis.call('GET', KEYS[1])
        if old and tonumber(old) >= tonumber(ARGV[1]) then return 0 end
        redis.call('SET', KEYS[1], ARGV[1]) return 1""",
        ScriptOutputType.INTEGER, new String[]{"bike:" + id}, v);
    // #endregion
    static void run(String title, Put put) throws Exception {
        try (var c = open(); var client = RedisClient.create("redis://127.0.0.1:" + redisPort())) {
            script(c, "DROP TABLE IF EXISTS bike_all; CREATE TABLE bike_all(id int PRIMARY KEY, version bigint); INSERT INTO bike_all SELECT g, 1 FROM generate_series(1, " + BIKES + ") g");
            var redis = client.connect().sync(); redis.flushall(); var on = new AtomicBoolean(true); int[] changes = {0};
            var changer = Thread.ofPlatform().start(() -> {                                    // 바뀔 때마다 원본에 적고 캐시에도 보내요
                try (var mine = open(); var link = client.connect()) { var random = new Random(25);
                    while (on.get()) { int id = 1 + random.nextInt(BIKES); String v = "" + one(mine, "UPDATE bike_all SET version = version + 1 WHERE id = ? RETURNING version", id); put.go(link.sync(), "" + id, v); changes[0]++; }
                } catch (Exception e) { throw new IllegalStateException(e); } });
            // #region copy
            for (var row : rows(c, "SELECT id, version FROM bike_all ORDER BY id")) {  // 사진 한 장
                var cell = row.split(" \\| ");
                put.go(redis, cell[0], cell[1]);             // 채우는 동안 이미 옛것이 되기도 해요
            }
            // #endregion
            on.set(false); changer.join(); int wrong = 0;
            for (var row : rows(c, "SELECT id, version FROM bike_all")) { var cell = row.split(" \\| "); if (!cell[1].equals(redis.get("bike:" + cell[0]))) wrong++; }
            say("%-22s 채우는 동안 변경 %,d번, 원본과 다른 자전거 %d대", title, changes[0], wrong);
        }
    }
    public static void main(String[] a) throws Exception { run("그냥 덮어쓰기", OVERWRITE); run("더 새것만 받기", NEWER_ONLY); System.exit(0); }
}
