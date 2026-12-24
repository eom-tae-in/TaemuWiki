package ch38;

import io.lettuce.core.RedisURI;
import io.lettuce.core.cluster.*;
import lab.*;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.*;

import static lab.Lab.*;

/** 슬롯을 옮기는 동안, 그리고 주 노드가 죽는 동안 1씩 더해요. 답을 받은 수와 저장된 수가 같을까요? */
public class CountWhileMoving {
    static final String KEY = "lab05:{A:B17}:count"; static final int SLOT = 15526;

    static RedisClusterClient open(Cluster c) {
        var client = RedisClusterClient.create(RedisURI.builder().withHost("127.0.0.1").withPort(c.nodes[0]).withTimeout(Duration.ofMillis(300)).build());
        client.setOptions(ClusterClientOptions.builder().topologyRefreshOptions(ClusterTopologyRefreshOptions.builder()
                .enableAllAdaptiveRefreshTriggers().adaptiveRefreshTriggersTimeout(Duration.ofSeconds(1)).enablePeriodicRefresh(Duration.ofSeconds(1)).build()).build());
        return client;
    }
    public static void main(String[] args) throws Exception {
        try (var c = new Cluster(1, 0)) {
            var client = open(c); var redis = client.connect().sync(); redis.set(KEY, "0");
            var stop = new AtomicBoolean(); var ok = new AtomicInteger(); var failed = new AtomicInteger();
            Runnable add = () -> { while (!stop.get()) try { redis.incr(KEY); ok.incrementAndGet(); } catch (Exception e) { failed.incrementAndGet(); pause(10); } };

            var t = Thread.ofPlatform().start(add); pause(300);
            int a = c.owner(c.nodes[0], KEY), b = c.nodes[0] == a ? c.nodes[1] : c.nodes[0];
            int moved = c.errors(a, "MOVED") + c.errors(b, "MOVED"), asked = c.errors(a, "ASK") + c.errors(b, "ASK");
            for (int i = 0; i < 6; i++) { c.move(SLOT, i % 2 == 0 ? a : b, i % 2 == 0 ? b : a); pause(200); }
            stop.set(true); t.join();
            say("슬롯을 여섯 번 옮기는 동안");
            say("   답을 받은 수와 저장된 수의 차이 %d, 앱이 본 오류 %d번", Long.parseLong(redis.get(KEY)) - ok.get(), failed.get());
            say("   서버가 돌려보낸 답: MOVED %s, ASK %s", some(c.errors(a, "MOVED") + c.errors(b, "MOVED") - moved), some(c.errors(a, "ASK") + c.errors(b, "ASK") - asked));

            redis.set(KEY, "0"); pause(300); ok.set(0); failed.set(0); stop.set(false); var t2 = Thread.ofPlatform().start(add); pause(300);
            int owner = c.owner(c.nodes[0], KEY); c.box.signal(owner, "KILL"); pause(6000); stop.set(true); t2.join();
            long kept = Long.parseLong(redis.get(KEY));
            say("주 노드가 죽고 복제본이 이어받는 동안");
            say("   답을 받은 수 %,d, 저장된 수 %,d, 앱이 본 오류 %s", ok.get(), kept, some(failed.get()));
            client.shutdown(0, 0, TimeUnit.SECONDS);
        }
    }
    static String some(int n) { return n == 0 ? "없음" : n + "번"; }
}
