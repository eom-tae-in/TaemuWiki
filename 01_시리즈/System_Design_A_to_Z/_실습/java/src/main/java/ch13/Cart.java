package ch13;

import static lab.Lab.*;

import com.sun.net.httpserver.*;
import io.lettuce.core.RedisClient;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

/** 찜 목록을 서버의 메모리에 둘 때와 함께 쓰는 저장소에 둘 때. serve로 켜고 try로 불러요. */
public class Cart {
    interface Store { void put(String who, String bike); String get(String who); }

    // #region stores
    static Store inMemory() {
        var map = new ConcurrentHashMap<String, String>();        // 이 서버만 알아요
        return new Store() {
            public void put(String who, String bike) { map.put(who, bike); }
            public String get(String who) { return map.get(who); }
        };
    }
    static Store shared() {
        var redis = connect();
        return new Store() {                                      // 모든 서버가 같은 것을 봐요
            public void put(String who, String bike) {
                redis.setex("cart:" + who, 600, bike);            // 10분 뒤 사라져요
            }
            public String get(String who) { return redis.get("cart:" + who); }
        };
    }
    // #endregion

    static io.lettuce.core.api.sync.RedisCommands<String, String> connect() { return RedisClient.create("redis://127.0.0.1:" + redisPort()).connect().sync(); }

    static void serve(int port, Store store) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0); s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/cart", x -> { try (x) {
            var who = x.getRequestHeaders().getFirst("X-User"); byte[] out = {};
            if (x.getRequestMethod().equals("PUT")) store.put(who, new String(x.getRequestBody().readAllBytes()));
            else { var v = store.get(who); out = (v == null ? "없음" : v).getBytes(); }
            x.getResponseHeaders().add("X-Server", String.valueOf(port)); x.sendResponseHeaders(200, out.length == 0 ? -1 : out.length); if (out.length > 0) x.getResponseBody().write(out); } });
        s.createContext("/ready", x -> { try (x) { x.sendResponseHeaders(200, -1); } });
        s.start();
    }

    static final Map<String, String> cookies = new ConcurrentHashMap<>();
    static HttpResponse<String> call(HttpClient http, String url, String who, String put) throws Exception {
        var q = HttpRequest.newBuilder(URI.create(url)).header("X-User", who); if (cookies.containsKey(who)) q.header("Cookie", cookies.get(who));
        var r = http.send(put == null ? q.build() : q.PUT(HttpRequest.BodyPublishers.ofString(put)).build(), HttpResponse.BodyHandlers.ofString());
        r.headers().firstValue("Set-Cookie").ifPresent(c -> cookies.put(who, c.split(";")[0])); return r;
    }
    public static void main(String[] a) throws Exception {
        if (a[0].equals("serve")) { serve(Integer.parseInt(a[1]), a[2].equals("redis") ? shared() : inMemory()); return; }
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build(); String url = a[1];
        switch (a[0]) {
            case "put" -> { for (int i = 0; i < 100; i++) call(http, url, "U" + i, "B" + i); save(); }
            case "get" -> { load(); int same = 0; var order = new ArrayList<>(java.util.stream.IntStream.range(0, 100).boxed().toList()); Collections.shuffle(order, new Random(7));
                for (int i : order) if (call(http, url, "U" + i, null).body().equals("B" + i)) same++; say("%s 100명 가운데 %3d명이 찜 목록을 찾음", a[2], same); }
            case "spread" -> {                                       // 연결 하나로 100번
                var where = new TreeMap<String, Integer>(); for (int i = 0; i < 100; i++) where.merge(call(http, url, "U0", null).headers().firstValue("X-Server").orElseThrow(), 1, Integer::sum);
                var n = new ArrayList<>(where.values()); if (n.size() < 2) n.add(0); say("%s 서버 1에 %d건, 서버 2에 %d건", a[2], Math.max(n.get(0), n.get(1)), Math.min(n.get(0), n.get(1))); }
        }
        System.exit(0);
    }
    static final java.nio.file.Path JAR = java.nio.file.Path.of(".runtime/cookies");
    static void save() throws Exception { java.nio.file.Files.write(JAR, cookies.entrySet().stream().map(e -> e.getKey() + "\t" + e.getValue()).toList()); }
    static void load() throws Exception { for (var l : java.nio.file.Files.readAllLines(JAR)) cookies.put(l.split("\t")[0], l.split("\t")[1]); }
}
