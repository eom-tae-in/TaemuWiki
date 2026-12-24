package ch18;

import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** 원본에 없는 대여소를 자꾸 물어요. "없음"도 짧게 적어 두면 어떻게 되나요? */
public class NoSuchStation {
    static final AtomicInteger db = new AtomicInteger();
    static final Map<String, String> table = new HashMap<>(Map.of("S1", "7"));

    // #region none
    static final String NONE = "∅";                               // 진짜 값으로는 나올 수 없는 표시
    static String find(RedisCommands<String, String> redis, String id,
                       boolean rememberNone) {
        String key = "lab05:{A:" + id + "}:info", v = redis.get(key);
        if (v != null) return v.equals(NONE) ? null : v;
        db.incrementAndGet();
        v = table.get(id);
        if (v != null) redis.setex(key, 30, v);
        else if (rememberNone) redis.setex(key, 3, NONE);         // 훨씬 짧게
        return v;
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            for (int i = 0; i < 1000; i++) find(redis, "S999", false);
            say("없는 S999를 1,000번: 원본 조회 %,d번", db.getAndSet(0));
            for (int i = 0; i < 1000; i++) find(redis, "S999", true);
            say("\"없음\"을 3초 적어 두면: 원본 조회 %,d번", db.getAndSet(0));

            table.put("S999", "7");                                // 그사이 대여소가 생겼어요
            say("S999를 새로 열었는데: %s", find(redis, "S999", true));
            redis.del("lab05:{A:S999}:info");                      // 만들 때 "없음"도 지워요
            say("만들면서 지우면: %s", find(redis, "S999", true));
            db.set(0);

            long before = redis.dbsize();
            for (int i = 0; i < 1000; i++) find(redis, "X" + i, true);
            say("매번 다른 가짜 번호 1,000개: 원본 조회 %,d번, 늘어난 키 %,d개", db.get(), redis.dbsize() - before);
            check(1000, db.get(), "적어 두는 것으로는 못 막아요");
        }
    }
}
