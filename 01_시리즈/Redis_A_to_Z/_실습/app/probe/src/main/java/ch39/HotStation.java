package ch39;

import com.github.benmanes.caffeine.cache.Caffeine;
import io.lettuce.core.*;
import io.lettuce.core.cluster.*;
import io.lettuce.core.cluster.api.sync.RedisAdvancedClusterCommands;
import lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

import static lab.Lab.*;

/** 대여소 하나를 20,000번 물어요. 가장 바쁜 노드가 받는 조회를 어떻게 줄일 수 있나요? */
public class HotStation {
    static final String HOT = "lab05:{A:S1}:bikes"; static final int READS = 20_000, COPIES = 8;

    // #region copies
    /** 같은 값을 이름만 바꿔 여덟 벌 둬요. 이름이 다르니 슬롯도 달라요. */
    static String copy(int i) { return "lab05:{A:S1#" + i + "}:bikes"; }

    static void write(RedisAdvancedClusterCommands<String, String> redis, String v) {
        for (int i = 0; i < COPIES; i++) redis.set(copy(i), v);   // 쓸 때는 모두
    }
    static String read(RedisAdvancedClusterCommands<String, String> redis, Random r) {
        return redis.get(copy(r.nextInt(COPIES)));                // 읽을 때는 하나만
    }
    // #endregion
    static void measure(Cluster c, String title, String cost, IntConsumer once) {
        for (int p : c.nodes) c.cli(p, "CONFIG", "RESETSTAT");
        for (int i = 0; i < READS; i++) once.accept(i);
        int all = 0, most = 0;
        for (int p : c.nodes) {
            var m = java.util.regex.Pattern.compile("cmdstat_get:calls=(\\d+)").matcher(c.cli(p, "INFO", "commandstats"));
            int n = m.find() ? Integer.parseInt(m.group(1)) : 0; all += n; most = Math.max(most, n);
        }
        say("%s  Redis가 받은 조회 %,6d번, 가장 바쁜 서버 %,6d번   %s", title, all, most, cost);
    }
    static int width(String s) { return s.chars().map(x -> x > 0x1100 ? 2 : 1).sum(); }
    static String pad(String s) { return s + " ".repeat(22 - width(s)); }

    public static void main(String[] args) {
        try (var c = new Cluster(1, 0)) {
            var client = RedisClusterClient.create(RedisURI.create("127.0.0.1", c.nodes[0])); var link = client.connect(); var redis = link.sync();
            redis.set(HOT, "12"); write(redis, "12"); pause(500);
            client.refreshPartitions();      // 받은 것이 없는 복제본은 읽기 후보에서 빠져서, 자료를 넣은 뒤에 배치를 다시 읽어요
            measure(c, pad("그대로"), "", i -> redis.get(HOT));
            var spread = client.connect(); spread.setReadFrom(ReadFrom.ANY); spread.sync().get(HOT);
            measure(c, pad("복제본에서도 읽기"), "늦은 값이 보일 수 있음", i -> spread.sync().get(HOT));
            var random = new Random(39);
            measure(c, pad("이름을 바꿔 8벌"), "쓰기 8번, 쓰는 동안 값이 섞임", i -> read(redis, random));
            var local = Caffeine.newBuilder().expireAfterWrite(Duration.ofSeconds(1)).<String, String>build();
            long t = System.nanoTime();
            measure(c, pad("서버 안에 1초"), "길면 1초 전의 값", i -> { local.get(HOT, redis::get); if (i % 200 == 0) pause(20); });
            say("   (서버 안 캐시는 %.0f초에 걸쳐 물었어요)", (System.nanoTime() - t) / 1e9);
            client.shutdown(0, 0, TimeUnit.SECONDS);
        }
    }
}
