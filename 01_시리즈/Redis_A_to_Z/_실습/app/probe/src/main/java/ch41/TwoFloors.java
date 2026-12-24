package ch41;

import com.github.benmanes.caffeine.cache.*;
import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** 대여소 10,000곳을 한 번씩 물어요. L1에는 6,500곳, Redis에는 나머지 가운데 2,800곳이 있어요. */
public class TwoFloors {
    static String key(int i) { return "lab05:{A:S" + i + "}:info"; }
    static final AtomicInteger db = new AtomicInteger(); static volatile boolean redisDown;

    // #region read
    static String read(Cache<String, String> l1, RedisCommands<String, String> l2,
                       Db mysql, int id) {
        return l1.get(key(id), k -> {
            String v = redisDown ? null : l2.get(k);          // 멈췄으면 바로 다음 층으로
            if (v != null) return v;
            db.incrementAndGet();
            return mysql.one("SELECT name FROM station WHERE id = ?", id);
        });
    }
    // #endregion

    static int[] hits(RedisCommands<String, String> l2) {
        String s = l2.info("stats"); int[] out = new int[2]; int i = 0;
        for (String f : List.of("keyspace_hits:", "keyspace_misses:")) { int p = s.indexOf(f) + f.length(); out[i++] = Integer.parseInt(s.substring(p, s.indexOf('\r', p))); }
        return out;
    }
    static Cache<String, String> warm() {
        Cache<String, String> l1 = Caffeine.newBuilder().maximumSize(20_000).recordStats().build();
        for (int i = 0; i < 6_500; i++) l1.put(key(i), "역" + i);
        return l1;
    }

    public static void main(String[] args) {
        try (var lab = Lab.redis(); var mysql = Db.mysql("rd41a")) {
            mysql.run("CREATE TABLE station (id INT PRIMARY KEY, name VARCHAR(40));\nINSERT INTO station WITH RECURSIVE n AS (SELECT /*+ SET_VAR(cte_max_recursion_depth=20000) */ 0 i UNION ALL SELECT i + 1 FROM n WHERE i < 9999) SELECT i, CONCAT('역', i) FROM n");
            var l2 = lab.cmd(); for (int i = 6_500; i < 9_300; i++) l2.set(key(i), "역" + i);

            var l1 = warm(); int[] a = hits(l2);
            for (int i = 0; i < 10_000; i++) check("역" + i, read(l1, l2, mysql, i), "이름");
            int[] b = hits(l2); var s = l1.stats(); int h = b[0] - a[0], m = b[1] - a[1];
            say("L1     물은 것 %,6d   적중 %,5d   다음으로 %,5d   적중률 %.0f%%", s.requestCount(), s.hitCount(), s.missCount(), s.hitRate() * 100);
            say("Redis  물은 것 %,6d   적중 %,5d   다음으로 %,5d   적중률 %.0f%%", h + m, h, m, 100.0 * h / (h + m));
            say("DB     물은 것 %,6d", db.get());
            say("전체로 보면 캐시에서 끝난 요청이 %.0f%%, 원본까지 간 요청이 %.0f%%예요", 100.0 * (s.hitCount() + h) / s.requestCount(), 100.0 * db.get() / s.requestCount());
            check(700, db.get(), "DB 조회"); int before = db.getAndSet(0);

            l1 = warm(); redisDown = true;
            for (int i = 0; i < 10_000; i++) read(l1, l2, mysql, i);
            say("");
            say("Redis가 멈추고 모두 원본으로 가면 DB %,d번. 평소의 %d배예요", db.get(), db.get() / before);
        }
    }
}
