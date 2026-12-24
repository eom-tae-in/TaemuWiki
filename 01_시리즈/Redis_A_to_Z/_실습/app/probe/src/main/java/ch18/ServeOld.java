package ch18;

import io.lettuce.core.SetArgs;
import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static lab.Lab.*;

/** 신선한 기간이 끝나면 옛값을 먼저 보여 주고 뒤에서 새로 읽어요. 원본이 멈췄을 때도 봐요. */
public class ServeOld {
    static final AtomicInteger db = new AtomicInteger();
    static volatile boolean down;
    static String fromDb() { db.incrementAndGet(); pause(300); if (down) throw new IllegalStateException("DB 응답 없음"); return "8"; }
    static final ExecutorService back = Executors.newFixedThreadPool(2);

    // #region old
    /** 값은 "신선한 시각의 끝|본문"이에요. 키의 유효기간은 그보다 길어요. */
    static String read(RedisCommands<String, String> redis, String key,
                       long freshMs, long keepMs) {
        String v = redis.get(key);
        if (v == null) return store(redis, key, freshMs, keepMs);          // 정말 없으면 기다려요
        long until = Long.parseLong(v.substring(0, v.indexOf('|')));
        var onlyOne = SetArgs.Builder.nx().px(1000);
        if (System.currentTimeMillis() > until
                && "OK".equals(redis.set(key + ":loading", "1", onlyOne)))
            back.execute(() -> told(() -> store(redis, key, freshMs, keepMs)));   // 한 명만 뒤에서
        return v.substring(v.indexOf('|') + 1);                            // 모두 바로 답을 받아요
    }
    // #endregion
    static String store(RedisCommands<String, String> redis, String key, long freshMs, long keepMs) {
        String body = fromDb();
        redis.psetex(key, keepMs, (System.currentTimeMillis() + freshMs) + "|" + body);
        return body;
    }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd(); String key = "lab05:{A:S1}:info";
            redis.psetex(key, 3000, (System.currentTimeMillis() - 1) + "|7");        // 신선한 기간이 막 끝난 7
            var slow = new LongAccumulator(Math::max, 0);
            var got = together(100, () -> { long t = System.nanoTime(); try { return read(redis, key, 500, 3000); } finally { slow.accumulate((System.nanoTime() - t) / 1_000_000); } });
            say("끝난 직후 100명: 받은 값 %s, 가장 늦은 답 %dms, 원본 조회 %d번", new TreeSet<>(got), slow.get(), db.get());
            pause(400);
            say("뒤에서 다 읽은 다음: %s", read(redis, key, 500, 3000));

            down = true; pause(600);
            say("원본이 멈춘 뒤 0.6초: %s", told(() -> read(redis, key, 500, 3000)));
            pause(2700);
            say("마지막 한도 3초가 지나면: %s", told(() -> read(redis, key, 500, 3000)));
        } finally { back.shutdownNow(); }
    }
}
