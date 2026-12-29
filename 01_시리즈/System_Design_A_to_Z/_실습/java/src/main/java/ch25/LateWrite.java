package ch25;

import static lab.Lab.*;

import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;
import java.sql.Connection;

/** 지우기까지 했는데 옛값이 돌아와요. 진짜 PostgreSQL과 Redis로 순서를 하나씩 밟아요. */
public class LateWrite {
    static RedisCommands<String, String> redis; static Connection c;
    static String db() throws Exception { return rows(c, "SELECT version, state FROM bike_now WHERE id = 'B18'").getFirst().replace(" | ", " "); }

    // #region guard
    static final String NEWER_ONLY = """
        local old = redis.call('HGET', KEYS[1], 'v')
        if old and tonumber(old) >= tonumber(ARGV[1]) then return 0 end
        redis.call('HSET', KEYS[1], 'v', ARGV[1], 'state', ARGV[2])
        return 1""";

    static void putIfNewer(String versionAndState) {
        var p = versionAndState.split(" ");
        redis.eval(NEWER_ONLY, ScriptOutputType.INTEGER,
                   new String[]{"bike:B18"}, p[0], p[1]);
    }
    // #endregion
    static void hold() throws Exception { write(c, "UPDATE bike_now SET version = 8, state = 'HELD' WHERE id = 'B18'"); }
    static void fresh() throws Exception { script(c, "DROP TABLE IF EXISTS bike_now; CREATE TABLE bike_now(id text PRIMARY KEY, version bigint, state text); INSERT INTO bike_now VALUES ('B18', 7, 'FREE')"); redis.flushall(); }
    static String cached() { return redis.hget("bike:B18", "v") + " " + redis.hget("bike:B18", "state"); }

    public static void main(String[] a) throws Exception {
        redis = RedisClient.create("redis://127.0.0.1:" + redisPort()).connect().sync(); c = open();
        fresh();
        // #region race
        String seen = db();                                  // 지도: 캐시가 비어 원본에서 7을 읽고 잠깐 멈춤
        hold();                                              // 대여: 원본을 8로
        redis.del("bike:B18");                               // 대여: 캐시를 지움
        var p = seen.split(" ");                             // 지도: 깨어나 아까 읽은 7을 채움
        redis.hset("bike:B18", java.util.Map.of("v", p[0], "state", p[1]));
        // #endregion
        say("%-26s 원본 %s   캐시 %s", "지우기만 하면", db(), cached());

        fresh(); putIfNewer(db()); redis.pexpire("bike:B18", 1000); hold();                             // 원본을 바꾼 앱이 지우기 전에 꺼졌어요
        say("%-26s 원본 %s   캐시 %s", "지운다는 소식이 사라지면", db(), cached());
        Thread.sleep(1100); if (redis.exists("bike:B18") == 0) putIfNewer(db());
        say("%-26s 원본 %s   캐시 %s", "만료 시간(1초)이 지나면", db(), cached());

        fresh(); seen = db(); hold(); putIfNewer(db()); putIfNewer(seen);
        say("%-26s 원본 %s   캐시 %s", "더 새것만 받으면", db(), cached());

        fresh(); seen = db(); hold(); putIfNewer(db()); redis.del("bike:B18"); putIfNewer(seen);        // 메모리가 모자라 열쇠가 통째로 밀려났다고 해요
        say("%-26s 원본 %s   캐시 %s", "그런데 열쇠가 사라지면", db(), cached());

        // #region repair
        putIfNewer(db());                                    // 원본을 다시 읽어 견줘요
        // #endregion
        say("%-26s 원본 %s   캐시 %s", "원본을 다시 읽으면", db(), cached()); System.exit(0);
    }
}
