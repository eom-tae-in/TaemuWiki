package ch36;

import io.lettuce.core.*;
import io.lettuce.core.cluster.*;
import io.lettuce.core.cluster.api.sync.RedisAdvancedClusterCommands;
import lab.*;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static lab.Lab.*;

/** 주 노드 하나가 죽거나 얼어요. 클러스터가 바꾼 때와 앱이 다시 되는 때를 따로 재요. */
public class TakeOver {
    static final String LOST = "lab05:{A:B17}:rev", ALIVE = "lab05:{B:B17}:rev";

    // #region refresh
    static ClusterClientOptions options(Duration every) {
        var refresh = ClusterTopologyRefreshOptions.builder()
                .enableAllAdaptiveRefreshTriggers();     // 이상한 낌새가 보이면 다시 물어요
        if (every != null)
            refresh.enablePeriodicRefresh(every);        // 낌새가 없어도 이만큼마다 물어요
        return ClusterClientOptions.builder()
                .topologyRefreshOptions(refresh.build()).build();
    }
    // #endregion
    static double again(RedisAdvancedClusterCommands<String, String> redis, long from, String key, int limit) {
        while (System.currentTimeMillis() - from < limit) {
            try { redis.incr(key); return (System.currentTimeMillis() - from) / 1000.0; } catch (Exception e) { pause(30); }
        }
        return -1;
    }
    static String sec(double s) { return s < 0 ? "15초가 지나도 실패" : String.format("%.1f초", s); }

    public static void main(String[] args) throws Exception {
        for (String how : new String[]{"KILL", "STOP"}) for (Duration every : new Duration[]{null, Duration.ofSeconds(2)}) try (var c = new Cluster(1, 0)) {
            var client = RedisClusterClient.create(RedisURI.builder().withHost("127.0.0.1").withPort(c.nodes[0]).withTimeout(Duration.ofMillis(300)).build());
            client.setOptions(options(every));
            var redis = client.connect().sync(); redis.set(LOST, "8"); redis.set(ALIVE, "3"); pause(300);
            int old = c.owner(c.nodes[0], LOST); long t = System.currentTimeMillis(); c.box.signal(old, how);
            double alive = again(redis, t, ALIVE, 2000); double[] server = {-1};
            var watch = Thread.ofPlatform().start(() -> {
                for (int now = old; now == old || now == 0; now = c.owner(c.nodes[0], LOST)) pause(20);
                server[0] = (System.currentTimeMillis() - t) / 1000.0;
            });
            double app = again(redis, t, LOST, 15_000); watch.join();
            say("주 노드가 %s, %s", how.equals("KILL") ? "죽음" : "얼어 있음", every == null ? "낌새가 있을 때만 묻기" : "2초마다도 묻기");
            say("   다른 노드의 키: %s", alive < 0.5 ? "멈추지 않음" : sec(alive) + " 멈춤");
            say("   복제본이 이어받음: %s, 앱에서 다시 됨: %s%s", sec(server[0]), sec(app), app < 0 ? "" : ", 값 " + redis.get(LOST));
            c.box.signal(old, "CONT"); client.shutdown(0, 0, TimeUnit.SECONDS);
        }
    }
}
