package lab;

import io.lettuce.core.*;
import io.lettuce.core.pubsub.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import redis.clients.jedis.Jedis;

/** 글 100개를 20ms마다 보내요. 1초에 받는 쪽의 연결을 끊고 잃은 것이 있는지 봐요.
 *  kv Talk pubsub | stream | crash | slow */
class Talk {
    static final String HOST = "10.0.20.30";
    static void kill(Jedis j, String name) {                     // 이름이 name인 손님의 연결을 끊어요
        for (String c : j.clientList().split("\n")) if (c.contains("name=" + name + " ")) j.clientKill(c.replaceAll(".* addr=(\\S+).*", "$1")); }
    static void report(Collection<Integer> got, int n) {
        var lost = new ArrayList<Integer>(); for (int i = 1; i <= n; i++) if (!got.contains(i)) lost.add(i);
        System.out.println("보낸 것 " + n + "   받은 것 " + new TreeSet<>(got).size() + "   잃은 것 " + lost + (got.size() > new TreeSet<>(got).size() ? "   두 번 받음 " + (got.size() - new TreeSet<>(got).size()) : ""));
    }
    public static void main(String[] a) throws Exception {
        var client = RedisClient.create(RedisURI.builder().withHost(HOST).withPort(6379).withClientName("hearer").build());
        var got = new ConcurrentLinkedQueue<Integer>();
        try (var j = new Jedis(HOST, 6379)) {
            j.del("bikes");
            switch (a[0]) {
                case "pubsub" -> {
                    var con = client.connectPubSub();
                    con.addListener(new RedisPubSubAdapter<String, String>() { public void message(String ch, String m) { got.add(Integer.parseInt(m)); } });
                    con.sync().subscribe("bikes"); var none = new ArrayList<Integer>();
                    for (int i = 1; i <= 100; i++) { if (i == 50) kill(j, "hearer"); if (j.publish("bikes", "" + i) == 0) none.add(i); Thread.sleep(20); }
                    Thread.sleep(500); report(got, 100); System.out.println("PUBLISH의 답이 0(들은 사람 없음)이던 것 " + none);
                }
                case "stream" -> {                              // 그룹으로 읽고, 처리한 뒤 XACK
                    var c = client.connect().sync(); c.xgroupCreate(XReadArgs.StreamOffset.from("bikes", "0"), "shop", XGroupCreateArgs.Builder.mkstream());
                    Thread.startVirtualThread(() -> { while (true) try {
                        for (var m : c.xreadgroup(Consumer.from("shop", "w1"), XReadArgs.Builder.block(500), XReadArgs.StreamOffset.lastConsumed("bikes"))) {
                            got.add(Integer.parseInt(m.getBody().get("n"))); c.xack("bikes", "shop", m.getId()); }
                    } catch (Exception e) { } });
                    for (int i = 1; i <= 100; i++) { if (i == 50) kill(j, "hearer"); j.xadd("bikes", Map.of("n", "" + i), redis.clients.jedis.params.XAddParams.xAddParams()); Thread.sleep(20); }
                    Thread.sleep(1500); report(got, 100); System.out.println("아직 확인 안 된 것 " + j.xpending("bikes", "shop").getTotal());
                }
                case "crash" -> {                               // w1이 10개를 받고 4개만 처리한 채 죽어요. w2가 이어받아요
                    var c = client.connect().sync(); c.xgroupCreate(XReadArgs.StreamOffset.from("bikes", "0"), "shop", XGroupCreateArgs.Builder.mkstream());
                    for (int i = 1; i <= 10; i++) j.xadd("bikes", Map.of("n", "" + i), redis.clients.jedis.params.XAddParams.xAddParams());
                    var took = c.xreadgroup(Consumer.from("shop", "w1"), XReadArgs.Builder.count(10), XReadArgs.StreamOffset.lastConsumed("bikes"));
                    for (var m : took.subList(0, 4)) c.xack("bikes", "shop", m.getId());
                    System.out.println("w1이 받은 것 " + took.size() + ", 확인한 것 4, 남은 것 " + j.xpending("bikes", "shop").getTotal());
                    System.out.println("w2가 새 글을 달라고 하면 " + c.xreadgroup(Consumer.from("shop", "w2"), XReadArgs.Builder.count(10), XReadArgs.StreamOffset.lastConsumed("bikes")).size() + "개");
                    Thread.sleep(1000);
                    var mine = c.xautoclaim("bikes", XAutoClaimArgs.Builder.xautoclaim(Consumer.from("shop", "w2"), Duration.ofMillis(500), "0")).getMessages();
                    System.out.println("w2가 0.5초 넘게 멈춘 것을 이어받으면 " + mine.stream().map(m -> m.getBody().get("n")).toList());
                }
                case "slow" -> {                                // 느린 청취자. 보내는 버퍼의 한도를 1MB로 줄여 봐요
                    j.configSet("client-output-buffer-limit", "pubsub 1mb 512kb 5");
                    var s = new java.net.Socket(); s.setReceiveBufferSize(4096); s.connect(new java.net.InetSocketAddress(HOST, 6379));
                    s.getOutputStream().write("SUBSCRIBE bikes\r\n".getBytes()); Thread.sleep(300); String big = "x".repeat(10_000);
                    long n = 0; while (j.publish("bikes", big) == 1 && n < 2000) n++;
                    System.out.println("안 읽는 청취자는 " + n + "번째(" + n * 10 + "KB) 뒤에 끊겼어요");
                    j.configSet("client-output-buffer-limit", "pubsub 32mb 8mb 60");
                }
            }
        }
        System.exit(0);
    }
}
