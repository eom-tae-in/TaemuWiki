package ch41;

import lab.*;

import java.util.*;
import java.util.function.IntFunction;

import static lab.Lab.*;

/** 지도 한 화면이 대여소 40곳을 읽어요. 키마다 95%가 있을 때, 화면 하나가 통째로 적중할 확률은? */
public class MapOf40 {
    static final int VIEWS = 20_000, KEYS = 40;
    static String key(int view, int i) { return "lab05:{V" + view + "}:" + i; }

    // #region fills
    /** 키마다 따로 95%. 만료되는 때가 제각각이에요. */
    static boolean[] each(Random r) {
        var have = new boolean[KEYS];
        for (int i = 0; i < KEYS; i++) have[i] = r.nextDouble() < 0.95;
        return have;
    }
    /** 한 지역의 키 40개가 함께 만료돼요. 화면 100개 중 95개는 모두 있고, 5개는 모두 없어요. */
    static boolean[] together(Random r) {
        var have = new boolean[KEYS];
        Arrays.fill(have, r.nextDouble() < 0.95);
        return have;
    }
    // #endregion

    static void run(Lab lab, String title, IntFunction<boolean[]> fill) {
        var redis = lab.cmd(); redis.flushall();                                     // 이 실험이 띄운 일회용 서버
        try (var link = lab.connect()) {
            link.setAutoFlushCommands(false); var waits = new ArrayList<io.lettuce.core.RedisFuture<?>>();
            for (int v = 0; v < VIEWS; v++) {
                boolean[] have = fill.apply(v);
                for (int i = 0; i < KEYS; i++) if (have[i]) waits.add(link.async().set(key(v, i), "1"));
                if (v % 500 == 499) { link.flushCommands(); io.lettuce.core.LettuceFutures.awaitAll(java.time.Duration.ofSeconds(30), waits.toArray(new io.lettuce.core.RedisFuture[0])); waits.clear(); }
            }
        }
        int hit = 0, all = 0, whole = 0, queries = 0;
        for (int v = 0; v < VIEWS; v++) {
            var keys = new String[KEYS]; for (int i = 0; i < KEYS; i++) keys[i] = key(v, i);
            // #region count
            long found = redis.mget(keys).stream().filter(kv -> kv.hasValue()).count();
            hit += (int) found; all += KEYS;
            if (found == KEYS) whole++;               // 화면 하나가 Redis에서 끝났어요
            else queries++;                           // 빠진 키를 모아 SQL 하나로 읽어요
            // #endregion
        }
        say("%s 키 적중률 %.1f%%  통째로 적중 %4.1f%%  화면당 빠진 키 %.1f개  DB로 %,6d번", pad(title, 17),
                100.0 * hit / all, 100.0 * whole / VIEWS, (all - hit) / (double) VIEWS, queries);
    }

    public static void main(String[] args) {
        say("계산: 0.95를 40번 곱하면 %.2f%%", Math.pow(0.95, 40) * 100);
        try (var lab = Lab.redis()) {
            var r = new Random(41);
            run(lab, "제각각 만료", v -> each(r));
            run(lab, "지역이 함께 만료", v -> together(r));
        }
    }
}
