package lab;

import io.lettuce.core.RedisClient;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import redis.clients.jedis.*;

/** 연결을 새로 열기, 여럿을 빌려 쓰기(Jedis의 풀), 하나를 함께 쓰기(Lettuce)를 견줘요.
 *  kv Share open | many | block | big | slow | empty */
class Share {
    static final String HOST = "10.0.20.30";
    static double ms(Callable<?> c) throws Exception { long t = System.nanoTime(); c.call(); return (System.nanoTime() - t) / 1e6; }
    static void all(int threads, int each, Callable<?> c) throws Exception {
        try (var pool = Executors.newFixedThreadPool(threads)) { for (int i = 0; i < threads; i++) pool.submit(() -> { for (int j = 0; j < each; j++) c.call(); return 0; }); } }

    public static void main(String[] a) throws Exception {
        var client = RedisClient.create("redis://" + HOST); var one = client.connect(); var get = one.sync();
        get.set("bike:7", "빌려줌"); get.get("bike:7");
        switch (a[0]) {
            case "open" -> {                                    // 200번 GET. 부를 때마다 새 연결, 하나를 계속
                System.out.printf("부를 때마다 새 연결  %.1fms%n", ms(() -> { for (int i = 0; i < 200; i++) try (var j = new Jedis(HOST, 6379)) { j.get("bike:7"); } return 0; }) / 200);
                try (var j = new Jedis(HOST, 6379)) { j.get("bike:7");
                    System.out.printf("연결 하나를 계속     %.1fms%n", ms(() -> { for (int i = 0; i < 200; i++) j.get("bike:7"); return 0; }) / 200); }
            }
            case "many" -> {                                    // 스레드 100개가 20번씩 = 2,000번 GET
                for (int size : new int[]{1, 8, 50}) {
                    var c = new ConnectionPoolConfig(); c.setMaxTotal(size); c.setMaxIdle(size);
                    try (var pool = redis.clients.jedis.RedisClient.builder().hostAndPort(HOST, 6379).poolConfig(c).build()) { all(100, 20, () -> pool.get("bike:7"));
                        System.out.printf("풀 %2d개             %5.0fms%n", size, ms(() -> { all(100, 20, () -> pool.get("bike:7")); return 0; })); } }
                for (int i = 0; i < 3; i++) all(100, 20, () -> get.get("bike:7"));
                System.out.printf("하나를 함께(Lettuce) %5.0fms%n", ms(() -> { all(100, 20, () -> get.get("bike:7")); return 0; }));
            }
            case "block" -> {                                   // 빈 줄에서 2초를 기다리는 명령과 같은 연결을 쓰면
                one.async().blpop(2, "없는-줄"); System.out.printf("같은 연결의 GET  %.0fms%n", ms(() -> get.get("bike:7")));
                one.async().blpop(2, "없는-줄"); try (var other = client.connect()) { var o = other.sync(); System.out.printf("다른 연결의 GET  %.0fms%n", ms(() -> o.get("bike:7"))); }
            }
            case "big" -> {                                     // 5MB짜리 값을 읽는 동안 작은 GET
                get.set("photo", "x".repeat(5_000_000));
                try (var other = client.connect()) { var o = other.sync(); o.get("bike:7");
                    var f = one.async().get("photo"); System.out.printf("같은 연결의 작은 GET  %.0fms%n", ms(() -> get.get("bike:7"))); f.get();
                    f = one.async().get("photo"); System.out.printf("다른 연결의 작은 GET  %.0fms%n", ms(() -> o.get("bike:7"))); f.get(); }
            }
            case "slow" -> {                                    // 키 백만 개. 한 손님이 무거운 명령을 하는 동안 다른 손님이 가장 오래 기다린 시간
                if (get.dbsize() < 1_000_000) get.eval("for i=1,1000000 do redis.call('set','k:'..i,i) end", io.lettuce.core.ScriptOutputType.STATUS);
                for (String how : new String[]{"아무것도 안 함", "KEYS k:99999*", "SCAN으로 천 개씩"}) {
                    var heavy = CompletableFuture.runAsync(() -> { try (var j = new Jedis(HOST, 6379)) { Thread.sleep(200);
                        if (how.startsWith("KEYS")) j.keys("k:99999*");
                        if (how.startsWith("SCAN")) { String c = "0"; do { c = j.scan(c, new redis.clients.jedis.params.ScanParams().match("k:99999*").count(1000)).getCursor(); } while (!c.equals("0")); }
                    } catch (InterruptedException e) { } });
                    double worst = 0; long end = System.nanoTime() + 700_000_000L;
                    while (System.nanoTime() < end || !heavy.isDone()) worst = Math.max(worst, ms(() -> get.get("bike:7")));
                    System.out.printf("%-14s 다른 손님의 GET 가장 오래 %.0fms%n", how, worst); }
            }
            case "empty" -> {                                   // 풀 8개를 모두 빌려 가고 안 돌려주면
                for (long wait : new long[]{-1, 200}) {
                    var c = new ConnectionPoolConfig(); if (wait > 0) c.setMaxWait(Duration.ofMillis(wait));
                    var pool = new JedisPool(new JedisPoolConfig(), HOST, 6379); if (wait > 0) pool.setMaxWait(Duration.ofMillis(wait));
                    for (int i = 0; i < 8; i++) pool.getResource();
                    var t = Executors.newVirtualThreadPerTaskExecutor().submit(() -> { try { pool.getResource(); return "빌림"; } catch (Exception e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); } });
                    long s = System.nanoTime(); String r; try { r = t.get(5, TimeUnit.SECONDS); } catch (TimeoutException e) { r = "아직도 기다림"; }
                    System.out.printf("기다릴 시간 %-6s %.1f초 뒤: %s%n", wait < 0 ? "기본값" : wait + "ms", (System.nanoTime() - s) / 1e9, r); }
            }
        }
        System.exit(0);
    }
}
