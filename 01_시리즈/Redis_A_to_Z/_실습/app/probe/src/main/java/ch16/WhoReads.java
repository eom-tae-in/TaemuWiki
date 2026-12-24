package ch16;

import com.github.benmanes.caffeine.cache.*;
import lab.*;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** 없을 때 누가 원본을 읽나요? 앱이 읽는 방법, 캐시가 읽는 방법, 끝나기 전에 미리 읽는 방법이에요. */
public class WhoReads {
    static final AtomicInteger db = new AtomicInteger();
    static volatile int version = 7;
    static String fromDb(String key) { db.incrementAndGet(); pause(100); return version + ":AVAILABLE"; }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            // #region aside
            String key = "lab05:{A:B17}:info";
            String seen = redis.get(key);
            if (seen == null) {                             // 앱이 알아채고
                seen = fromDb(key);                         // 앱이 읽어서
                redis.setex(key, 30, seen);                 // 앱이 넣어요
            }
            // #endregion
            say("캐시 어사이드: %s, 원본 조회 %d번", seen, db.getAndSet(0));
        }
        // #region through
        LoadingCache<String, String> cache = Caffeine.newBuilder()
                .expireAfterWrite(30, TimeUnit.SECONDS)
                .refreshAfterWrite(1, TimeUnit.SECONDS)     // 1초가 지나면 뒤에서 미리 새로 읽어요
                .build(WhoReads::fromDb);                   // 읽는 방법을 캐시에 맡겨요
        String first = cache.get("A:B17");
        // #endregion
        say("리드 스루: %s, 원본 조회 %d번", first, db.getAndSet(0));
        version = 8; pause(1100);
        long t = System.nanoTime();
        String now = cache.get("A:B17");
        say("1초 뒤 원본이 8이 됐을 때 바로 받은 값: %s (%.0fms)", now, (System.nanoTime() - t) / 1e6);
        pause(300);
        say("뒤에서 다 읽은 다음: %s, 원본 조회 %d번", cache.get("A:B17"), db.get());
        check("8:AVAILABLE", cache.get("A:B17"), "새 값");
    }
}
