package lab;

import io.lettuce.core.*;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import java.time.Duration;
import java.util.*;

/** Sentinel에게 대장을 물어 이어지고, 10ms마다 번호를 하나씩 써요. "됐다"고 들은 것이 나중에도 있는지 봐요.
 *  kv Fail 초 [WAIT할 복제본 수]   */
class Fail {
    static long start = System.nanoTime();
    static void say(String f, Object... a) { System.out.printf("%5.1f초  %s%n", (System.nanoTime() - start) / 1e9, String.format(f, a)); }
    public static void main(String[] a) throws Exception {
        java.util.logging.LogManager.getLogManager().reset();
        int secs = Integer.parseInt(a[0]), copies = a.length > 1 ? Integer.parseInt(a[1]) : 0;
        var uri = RedisURI.builder().withSentinel("10.0.20.31", 26379).withSentinel("10.0.20.32", 26379).withSentinel("10.0.20.33", 26379).withSentinelMasterId("shop").withTimeout(Duration.ofMillis(500)).build();
        var client = RedisClient.create(); client.setOptions(ClientOptions.builder().disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS).build());
        var ear = client.connectPubSub(RedisURI.create("redis://10.0.20.32:26379"));
        ear.addListener(new RedisPubSubAdapter<String, String>() { public void message(String ch, String m) {
            if (ch.equals("+switch-master")) say("Sentinel: 대장이 %s에서 %s(으)로", m.split(" ")[1], m.split(" ")[3]);
            else if (m.startsWith("master shop")) say("Sentinel: %s", ch.equals("+sdown") ? "나는 대장이 죽었다고 봐요" : "여럿이 죽었다고 봐요"); } });
        ear.sync().subscribe("+sdown", "+odown", "+switch-master");
        var con = client.connect(uri); var c = con.sync(); c.flushall();
        var ok = new ArrayList<Integer>(); boolean down = false; double fell = 0; start = System.nanoTime(); int i = 0;
        while (System.nanoTime() - start < secs * 1_000_000_000L) {
            i++;
            try {
                c.set("k:" + i, "1"); if (copies > 0 && c.waitForReplication(copies, 100) < copies) throw new RedisException("복제본이 못 받음");
                ok.add(i); if (down) { say("다시 써져요. 멈춘 시간 %.1f초", (System.nanoTime() - start) / 1e9 - fell); down = false; }
            } catch (Exception e) { if (!down) { say("못 써요: %s", e.getMessage()); down = true; fell = (System.nanoTime() - start) / 1e9; } }
            Thread.sleep(10);
        }
        try (var now = client.connect(uri)) {
            var lost = ok.stream().filter(n -> now.sync().exists("k:" + n) == 0).toList();
            System.out.println("된다고 들은 것 " + ok.size() + ", 그중 사라진 것 " + lost.size() + (lost.isEmpty() ? "" : " (k:" + lost.getFirst() + "부터 k:" + lost.getLast() + "까지)"));
        }
        System.exit(0);
    }
}
