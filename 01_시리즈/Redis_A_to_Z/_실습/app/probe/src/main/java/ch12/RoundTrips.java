package ch12;

import io.lettuce.core.LettuceFutures;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisFuture;
import io.lettuce.core.api.StatefulRedisConnection;
import lab.Lab;
import lab.Relay;

import java.time.Duration;
import java.util.*;

import static lab.Lab.*;

/** 천 곳의 남은 대수를 하나씩, 묶어서, 명령 하나로 읽어요. 오가는 길에 1ms씩 걸리게 했어요. */
public class RoundTrips {
    static final int N = 1000;

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            for (int i = 0; i < N; i++) lab.cmd().set("lab05:{A:S" + i + "}:left", "" + i % 16);
            for (long oneWay : new long[]{0, 1000}) {
                try (var road = new Relay(lab.port, oneWay)) {
                    var client = RedisClient.create("redis://127.0.0.1:" + (oneWay == 0 ? lab.port : road.port()));
                    var link = client.connect();
                    var keys = new ArrayList<String>();
                    for (int i = 0; i < N; i++) keys.add("lab05:{A:S" + i + "}:left");
                    for (int warm = 0; warm < 5; warm++) piped(link, keys);
                    say(oneWay == 0 ? "같은 컴퓨터 안에서" : "가는 데 1ms, 오는 데 1ms 걸리는 길에서");
                    for (int warm = 0; warm < 2000 && oneWay == 0; warm++) link.sync().get(keys.getFirst());

                    long t = System.nanoTime();
                    for (String k : keys) link.sync().get(k);
                    row("GET을 하나씩", t);

                    t = System.nanoTime();
                    check(N, piped(link, keys).size(), "답의 수");
                    row("GET 천 개를 파이프라인으로", t);

                    t = System.nanoTime();
                    check(N, link.sync().mget(keys.toArray(String[]::new)).size(), "답의 수");
                    row("MGET 한 번", t);
                    client.shutdown();
                }
            }
        }
    }

    // #region pipe
    static List<String> piped(StatefulRedisConnection<String, String> link,
                              List<String> keys) {
        link.setAutoFlushCommands(false);              // 명령을 쌓아 두기만 해요
        try {
            var waiting = new ArrayList<RedisFuture<String>>();
            for (String k : keys) waiting.add(link.async().get(k));
            link.flushCommands();                      // 한꺼번에 보내요
            var all = waiting.toArray(RedisFuture[]::new);
            LettuceFutures.awaitAll(Duration.ofSeconds(5), all);
            return waiting.stream()                    // 답은 하나씩 확인해요
                    .map(f -> f.toCompletableFuture().join()).toList();
        } finally { link.setAutoFlushCommands(true); }
    }
    // #endregion

    static void row(String name, long start) {
        say("  %-22s %,8.1fms", name, (System.nanoTime() - start) / 1e6);
    }
}
