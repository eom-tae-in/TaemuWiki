package ch18;

import lab.*;

import java.util.*;

import static lab.Lab.*;

/** 대여소 5천 곳을 한꺼번에 채웠어요. 유효기간이 모두 같을 때와 조금씩 다를 때, 0.2초마다 몇 곳을 다시 읽나요? */
public class SameMoment {
    static final int N = 5000;
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.connect().async(); var rnd = new Random(7);
            String[] keys = new String[N];
            for (int i = 0; i < N; i++) keys[i] = "lab05:{A:S" + i + "}:info";
            for (boolean spread : new boolean[]{false, true}) {
                redis.flushall().get();
                var ttl = new long[N];
                for (int i = 0; i < N; i++) {
                    // #region jitter
                    long base = 2000;
                    ttl[i] = spread ? base + rnd.nextLong(base) : base;        // 2~4초 사이로 흩뜨려요
                    // #endregion
                }
                long start = System.nanoTime();
                io.lettuce.core.RedisFuture<?> last = null;
                for (int i = 0; i < N; i++) last = redis.psetex(keys[i], ttl[i], "7");
                last.get();
                var bars = new ArrayList<Integer>(); var done = new boolean[N];
                for (int tick = 1; tick <= 21; tick++) {
                    long left = start + tick * 200_000_000L - System.nanoTime(); if (left > 0) pause(left / 1_000_000);
                    var seen = redis.mget(keys).get(); int miss = 0;
                    for (int i = 0; i < N; i++) if (!done[i] && !seen.get(i).hasValue()) { done[i] = true; miss++; }   // 원본에서 다시 읽을 곳
                    bars.add(miss);
                }
                say("%s: 0.2초에 가장 많이 다시 읽은 수 %,d곳", spread ? "2~4초로 흩뜨리면" : "모두 2초면", Collections.max(bars));
                say("   %s", bars);
                check(N, bars.stream().mapToInt(x -> x).sum(), "모두 한 번씩");
            }
        }
    }
}
