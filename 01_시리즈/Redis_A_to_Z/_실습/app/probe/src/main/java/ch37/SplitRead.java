package ch37;

import io.lettuce.core.cluster.RedisClusterClient;
import io.lettuce.core.RedisURI;
import lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static lab.Lab.*;

/** Lettuce는 여러 슬롯의 MGET을 저절로 나눠 보내요. 한 번에 읽은 것과 같을까요? */
public class SplitRead {
    static final String[] FAR = {"lab05:{A:B17}:n", "lab05:{B:B17}:n", "lab05:{A:B1}:n"}, NEAR = {"lab05:{A:B17}:a", "lab05:{A:B17}:b", "lab05:{A:B17}:c"};
    static int calls(Cluster c, String cmd) {
        int sum = 0; var line = java.util.regex.Pattern.compile("cmdstat_" + cmd + ":calls=(\\d+)");
        for (int p : c.nodes) { var m = line.matcher(c.cli(p, "INFO", "commandstats")); if (m.find()) sum += Integer.parseInt(m.group(1)); }
        return sum;
    }
    static Map<String, String> all(String[] keys, int v) { var m = new LinkedHashMap<String, String>(); for (var k : keys) m.put(k, "" + v); return m; }

    public static void main(String[] args) throws Exception {
        try (var c = new Cluster(0, 0, "--cluster-require-full-coverage", "no")) {
            var client = RedisClusterClient.create(RedisURI.builder().withHost("127.0.0.1").withPort(c.nodes[0]).withTimeout(Duration.ofMillis(500)).build());
            var redis = client.connect().sync(); var writer = client.connect().sync();
            for (var keys : List.of(FAR, NEAR)) {
                redis.mset(all(keys, 0)); int before = calls(c, "mget"); redis.mget(keys);
                say("%s", keys == FAR ? "슬롯이 다른 세 키" : "중괄호로 묶은 세 키");
                say("   mget을 한 번 불렀을 때 서버가 받은 MGET: %d번", calls(c, "mget") - before);
                var stop = new AtomicBoolean(); var t = Thread.ofPlatform().start(() -> { for (int v = 1; !stop.get(); v++) writer.mset(all(keys, v)); });
                int mixed = 0; for (int i = 0; i < 5_000; i++) if (redis.mget(keys).stream().map(k -> k.getValue()).distinct().count() > 1) mixed++;
                stop.set(true); t.join();
                say("   셋을 늘 같은 값으로 함께 쓰는 동안 5,000번 읽기: 섞인 답 %s", mixed + "번");
            }
            c.box.signal(c.owner(c.nodes[0], FAR[0]), "KILL"); pause(1500);
            String r; try { r = redis.mget(FAR).toString(); } catch (Exception e) { r = "전체가 오류 " + e.getClass().getSimpleName(); }
            say("노드 하나가 죽은 뒤 세 키의 mget: %s", r);
            say("   하나씩 물으면: %s", ask(redis::get));
            client.shutdown(0, 0, java.util.concurrent.TimeUnit.SECONDS);
        }
    }
    static String ask(java.util.function.Function<String, String> get) {
        var out = new ArrayList<String>();
        for (var k : FAR) { try { out.add(get.apply(k)); } catch (Exception e) { out.add("오류"); } }
        return "" + out.stream().map(v -> v.equals("오류") ? v : "값 있음").toList();
    }
}
