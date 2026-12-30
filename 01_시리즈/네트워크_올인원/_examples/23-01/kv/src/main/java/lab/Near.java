package lab;

import io.lettuce.core.*;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.resource.*;
import io.lettuce.core.support.caching.*;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.*;

/** 앱 안에 둔 캐시가 옛 값을 붙들고 있는 때를 봐요. 가격의 원본은 Redis의 price:7이에요.
 *  kv Near speed | pubsub [clear] | track [clear]   clear는 다시 이어질 때 앱 안 캐시를 비워요 */
class Near {
    static long start = System.nanoTime(); static void say(String f, Object... a) { System.out.printf("%5.1f초  %s%n", (System.nanoTime() - start) / 1e9, String.format(f, a)); }
    public static void main(String[] a) throws Exception {
        java.util.logging.LogManager.getLogManager().reset();
        boolean clear = a.length > 1; var shop = RedisClient.create("redis://10.0.20.30").connect().sync(); shop.set("price:7", "9900");
        var slow = ClientResources.builder().reconnectDelay(Delay.constant(Duration.ofSeconds(2))).build();       // 끊기면 2초 뒤에 다시 이어요
        var client = RedisClient.create(slow, "redis://10.0.20.30"); Map<String, String> near = new ConcurrentHashMap<>();
        if (a[0].equals("speed")) { near.put("price:7", "9900"); for (int k = 0; k < 2; k++) for (String w : new String[]{"앱 안", "Redis"}) { int n = w.equals("Redis") ? 500 : 5_000_000; long t = System.nanoTime(), sum = 0;
            for (int i = 0; i < n; i++) sum += (w.equals("Redis") ? shop.get("price:7") : near.get("price:7")).length(); if (k > 0) System.out.printf("%s  한 번에 %.6fms%n", w, (System.nanoTime() - t) / 1e6 / n); } System.exit(0); }
        java.util.function.Supplier<String> read; long id; start = System.nanoTime();
        if (a[0].equals("pubsub")) {
            var data = client.connect().sync(); var ear = client.connectPubSub(); id = ear.sync().clientId();
            ear.addListener(new RedisPubSubAdapter<String, String>() {
                public void message(String ch, String key) { near.remove(key); say("알림을 받아 %s를 비웠어요", key); }
                public void subscribed(String ch, long n) { if (clear) { near.clear(); say("구독이 이어져 앱 안 캐시를 모두 비웠어요"); } } });
            ear.sync().subscribe("bye"); read = () -> near.computeIfAbsent("price:7", data::get);
        } else {
            var con = client.connect(); id = con.sync().clientId();
            CacheFrontend<String, String> front = ClientSideCaching.enable(CacheAccessor.forMap(near), con, TrackingArgs.Builder.enabled());
            if (clear) con.addListener(new RedisConnectionStateAdapter() { public void onRedisConnected(RedisChannelHandler<?, ?> c, java.net.SocketAddress s) { con.async().clientTracking(TrackingArgs.Builder.enabled()); near.clear(); say("다시 이어져 추적을 켜고 앱 안 캐시를 모두 비웠어요"); } });
            read = () -> front.get("price:7");
        }
        Runnable look = () -> say("앱 안 %s원, Redis %s원", read.get(), shop.get("price:7"));
        look.run(); change(shop, "12900", a[0]); look.run();
        shop.clientKill(KillArgs.Builder.id(id)); say("알림을 받던 연결이 끊겼어요"); Thread.sleep(500);
        change(shop, "15900", a[0]); Thread.sleep(3500); look.run(); Thread.sleep(6000); look.run();
        change(shop, "17900", a[0]); look.run(); System.exit(0);
    }
    static void change(io.lettuce.core.api.sync.RedisCommands<String, String> shop, String won, String how) throws Exception {
        shop.set("price:7", won); say("가격을 %s원으로 바꿨어요", won); if (how.equals("pubsub")) shop.publish("bye", "price:7"); Thread.sleep(200); }
}
