package ch19;

import com.github.benmanes.caffeine.cache.*;
import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** 서버 안(L1), Redis(L2), 원본의 세 단계. 값은 "원본에서 읽은 시각|버전:상태"로 담아요. */
public class TwoLevel {
    final RedisCommands<String, String> redis;
    final Cache<String, String> near;
    final long nearMs, sharedMs;
    int hitNear, hitShared, hitSource;

    TwoLevel(RedisCommands<String, String> redis, long nearMs, long sharedMs) {
        this.redis = redis; this.nearMs = nearMs; this.sharedMs = sharedMs;
        near = Caffeine.newBuilder().maximumSize(10_000).expireAfterWrite(nearMs, TimeUnit.MILLISECONDS).build();
    }

    // #region read
    String read(String key, Supplier<Object> source) {
        String v = near.getIfPresent(key);                       // 1. 내 서버 안
        if (v != null) { hitNear++; return v; }
        v = redis.get(key);                                      // 2. 함께 쓰는 Redis
        if (v != null) hitShared++;
        else {
            hitSource++;
            long readAt = System.currentTimeMillis();            // 읽기 "전" 시각이에요
            v = readAt + "|" + source.get();                     // 3. 원본. 시각을 함께 적어요
            redis.psetex(key, sharedMs, v);
        }
        near.put(key, v);
        return v;
    }
    // #endregion
    static long age(String v)  { return System.currentTimeMillis() - Long.parseLong(v.substring(0, v.indexOf('|'))); }
    static String body(String v) { return v == null ? null : v.substring(v.indexOf('|') + 1); }
}
