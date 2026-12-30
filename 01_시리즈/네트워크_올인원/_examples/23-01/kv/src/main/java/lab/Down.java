package lab;

import io.lettuce.core.*;
import io.lettuce.core.resource.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import com.github.benmanes.caffeine.cache.*;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Function;

/** Redis가 멈췄을 때 앱이 얼마나 기다리는지, 돌아온 뒤 언제 다시 이어지는지 봐요.
 *  kv Down serve 초 [60000|200|reject]   톰캣 스레드 8개가 초마다 20건을 받아요. Redis가 안 되면 DB(20ms)에서 읽어요
 *  kv Down back 초 [기본|1s]             Redis의 문이 열린 뒤 앱이 몇 초 만에 다시 읽는지
 *  kv Down mute 초 [기본|5s]             연결만 조용히 죽었을 때 몇 초 만에 다시 읽는지(5s는 TCP_USER_TIMEOUT)
 *  kv Down flood 초 [none|local]         Redis가 없을 때 DB로 가는 읽기의 수 */
class Down {
    static final RedisURI URI = RedisURI.create("redis://10.0.20.30");
    static long start; static double now() { return (System.nanoTime() - start) / 1e9; }

    public static void main(String[] a) throws Exception {
        java.util.logging.LogManager.getLogManager().reset();
        int secs = Integer.parseInt(a[1]); String how = a.length > 2 ? a[2] : "기본";
        var res = ClientResources.builder(); var opt = ClientOptions.builder();
        if (how.equals("1s")) res.reconnectDelay(Delay.fullJitter(Duration.ofMillis(100), Duration.ofSeconds(1), 100, TimeUnit.MILLISECONDS));
        if (how.equals("reject")) opt.disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS);
        if (how.equals("5s")) opt.socketOptions(SocketOptions.builder().tcpUserTimeout(SocketOptions.TcpUserTimeoutOptions.builder().enable().tcpUserTimeout(Duration.ofSeconds(5)).build()).build());
        var client = RedisClient.create(res.build()); client.setOptions(opt.build());
        if (a[0].equals("flood")) { flood(secs, how); System.exit(0); }
        var con = client.connect(URI); var redis = con.sync(); redis.set("bike:7", "빌려줌"); start = System.nanoTime();
        if (a[0].equals("serve")) { con.setTimeout(Duration.ofMillis(how.matches("\\d+") ? Long.parseLong(how) : how.equals("reject") ? 200 : 60000)); serve(secs, redis); }
        else { con.setTimeout(Duration.ofMillis(200)); watch(secs, redis, a[0].equals("back")); }
        System.exit(0);
    }

    static void serve(int secs, io.lettuce.core.api.sync.RedisCommands<String, String> redis) throws Exception {
        var tomcat = Executors.newFixedThreadPool(8); var cache = new AtomicInteger(); var db = new AtomicInteger(); int came = 0, all = 0;
        System.out.println("  초   들어옴  Redis로   DB로  밀린 요청");
        for (int s = 1; s <= secs; s++) {
            for (int i = 0; i < 20; i++) { came++; tomcat.submit(() -> {
                try { redis.get("bike:7"); cache.incrementAndGet(); }
                catch (RedisException e) { try { Thread.sleep(20); } catch (InterruptedException x) { } db.incrementAndGet(); } });
                Thread.sleep(50); }
            int c = cache.getAndSet(0), d = db.getAndSet(0); all += c + d; System.out.printf("%3d %7d %7d %7d %8d%n", s, 20, c, d, came - all);
        }
    }

    static void watch(int secs, io.lettuce.core.api.sync.RedisCommands<String, String> redis, boolean door) throws Exception {
        boolean down = false; double fell = 0; var open = new AtomicReference<Double>();
        if (door) Thread.startVirtualThread(() -> { boolean shut = false; while (true) { try { Thread.sleep(100); try (var s = new Socket()) { s.connect(new InetSocketAddress("10.0.20.30", 6379), 300); if (shut) { open.set(now()); System.out.printf("%5.1f초  Redis가 돌아왔어요%n", now()); shut = false; } } } catch (Exception e) { shut = true; } } });
        while (now() < secs) {
            try { redis.get("bike:7"); if (down) { System.out.printf("%5.1f초  앱이 다시 읽어요. 못 읽은 시간 %.1f초%s%n", now(), now() - fell, open.get() == null ? "" : String.format(", 돌아온 뒤 %.1f초", now() - open.get())); down = false; } }
            catch (RedisException e) { if (!down) { down = true; fell = now(); System.out.printf("%5.1f초  앱이 못 읽어요: %s%n", now(), e.getMessage()); } }
            Thread.sleep(50);
        }
        if (down) System.out.printf("%5.1f초  끝까지 못 읽었어요%n", now());
    }

    static void flood(int secs, String how) throws Exception {          // 초마다 800건, 인기 있는 자전거 20대. DB는 한 번에 10건, 한 건에 20ms
        var desks = new Semaphore(10); var calls = new AtomicInteger(); var took = new ConcurrentLinkedQueue<Double>();
        Cache<Integer, String> near = Caffeine.newBuilder().maximumSize(10_000).expireAfterWrite(Duration.ofSeconds(1)).build();
        Function<Integer, String> db = bike -> { calls.incrementAndGet(); desks.acquireUninterruptibly(); try { Thread.sleep(20); return "빌려줌"; } catch (InterruptedException e) { return null; } finally { desks.release(); } };
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            long next = System.nanoTime(); for (int i = 0; i < secs * 800; i++) { int bike = i % 20; long t = System.nanoTime();
                pool.submit(() -> { if (how.equals("local")) near.get(bike, db); else db.apply(bike);
                    took.add((System.nanoTime() - t) / 1e6); return 0; });
                next += 1_250_000; long left = next - System.nanoTime(); if (left > 0) TimeUnit.NANOSECONDS.sleep(left); }
        }
        var s = took.stream().sorted().toList(); System.out.printf("%s 요청 %,d건  DB로 %,d번  가장 느린 1%%는 %,.0fms보다 오래%n", how.equals("local") ? "앱 안 캐시 1초" : "캐시 없음     ", s.size(), calls.get(), s.get((int) (s.size() * 0.99)));
    }
}
