package lab;

import io.lettuce.core.*;
import io.lettuce.core.cluster.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/** 클러스터에 키 3,000개를 읽어요. 지도가 없는 손님은 몇 번이나 다른 데로 가라는 말을 듣나요.
 *  kv Slots map | kv Slots watch 초 [1s|off]   1s면 지도를 1초마다 새로 받고, off면 저절로는 안 고쳐요 */
class Slots {
    static String ask(int node, String cmd) throws Exception {                       // 지도 없이 노드 하나에게 직접
        try (var s = new Socket("10.0.20." + node, 6379)) { s.getOutputStream().write((cmd + "\r\n").getBytes()); var b = new byte[4096]; int n = s.getInputStream().read(b); return new String(b, 0, n, StandardCharsets.UTF_8).trim(); }
    }
    public static void main(String[] a) throws Exception {
        java.util.logging.LogManager.getLogManager().reset();
        if (a[0].equals("map")) {
            int moved = 0; for (int i = 0; i < 300; i++) if (ask(31, "GET bike:" + i).startsWith("-MOVED")) moved++;
            System.out.println("31번에게만 300번 물음: MOVED " + moved + "번");
            var c = RedisClusterClient.create("redis://10.0.20.31"); var con = c.connect(); var slots = new HashMap<String, Integer>();
            long t = System.nanoTime(); for (int i = 0; i < 300; i++) con.sync().get("bike:" + i); double ms = (System.nanoTime() - t) / 1e6;
            for (int i = 0; i < 300; i++) slots.merge(con.getPartitions().getMasterBySlot(SlotHash.getSlot("bike:" + i)).getUri().getHost(), 1, Integer::sum);
            System.out.printf("지도를 가진 손님(Lettuce): 300번에 %.0fms, 나눠 간 곳 %s%n", ms, new TreeMap<>(slots));
        } else {                                                                     // 10ms마다 세 대장의 키를 하나씩 읽고 쓰기
            var c = RedisClusterClient.create(RedisURI.builder().withHost("10.0.20.31").withTimeout(Duration.ofMillis(500)).build());
            var opt = ClusterTopologyRefreshOptions.builder(); if (a.length > 2) { if (a[2].equals("off")) opt.disableAllAdaptiveRefreshTriggers(); else opt.enablePeriodicRefresh(Duration.parse("PT" + a[2])); }
            c.setOptions(ClusterClientOptions.builder().topologyRefreshOptions(opt.build()).disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS).build());
            var con = c.connect().sync(); String[] key = {"n:1", "n:2", "n:4"}; double[] fell = {-1, -1, -1}; for (int k = 0; k < 3; k++) { int j = 0; while (SlotHash.getSlot("n:" + j) * 3 / 16384 != k) j++; key[k] = "n:" + j; }
            for (int i = 0; i < 100; i++) try { for (String k : key) con.incr(k); Thread.sleep(5); } catch (RedisException e) { Thread.sleep(50); }
            long start = System.nanoTime(); double now;
            while ((now = (System.nanoTime() - start) / 1e9) < Integer.parseInt(a[1])) {
                for (int k = 0; k < 3; k++) try { con.incr(key[k]); if (fell[k] >= 0) { System.out.printf("%5.1f초  %d번째 조각이 다시 돼요. 멈춘 시간 %.1f초%n", now, k + 1, now - fell[k]); fell[k] = -1; } }
                    catch (Exception e) { if (fell[k] < 0) { fell[k] = now; System.out.printf("%5.1f초  %d번째 조각이 안 돼요: %s%n", now, k + 1, e.getMessage()); } }
                Thread.sleep(10);
            }
            for (int k = 0; k < 3; k++) if (fell[k] >= 0) System.out.printf("끝까지 안 된 것: %d번째 조각(%.1f초부터)%n", k + 1, fell[k]);
        }
        System.exit(0);
    }
}
