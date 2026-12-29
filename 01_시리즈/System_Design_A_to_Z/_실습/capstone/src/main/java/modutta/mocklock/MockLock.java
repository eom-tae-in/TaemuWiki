package modutta.mocklock;

import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import tools.jackson.databind.json.JsonMapper;

/** 모의 잠금장치예요. 진짜 자물쇠가 아니라 프로그램이에요. 대여 서비스와 따로 켜요.
 *  켤 때:  java -cp … modutta.mocklock.MockLock 포트 대여서비스주소
 *  바꿀 것: POST /mode 에 confirm=on|off, delay=밀리초, hang=지역(그 지역의 장치가 답하지 않음) */
public class MockLock {
    record Seen(int moves) {}
    static final Map<String, Integer> moves = new ConcurrentHashMap<>();     // 자전거마다 실제로 움직인 횟수
    static final Map<String, Long> done = new ConcurrentHashMap<>();         // 이미 한 명령의 번호와 세대
    static final Map<String, Long> newest = new ConcurrentHashMap<>();       // 자전거마다 본 가장 큰 세대
    static final java.util.concurrent.atomic.AtomicInteger asked = new java.util.concurrent.atomic.AtomicInteger(); static final Set<String> texts = ConcurrentHashMap.newKeySet();
    static volatile boolean confirm = true; static volatile long delay = 50; static volatile String hang = "";

    public static void main(String[] a) throws Exception {
        String home = a[1]; var json = new JsonMapper(); var http = HttpClient.newHttpClient();
        var later = Executors.newScheduledThreadPool(2);
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.parseInt(a[0])), 0);
        // #region device
        s.createContext("/commands", x -> { try (x) {
            var c = json.readTree(x.getRequestBody().readAllBytes());
            String id = c.get("command_id").asString(), bike = c.get("tenant_id").asString() + "/" + c.get("bike_id").asString();
            long gen = c.get("generation").asLong();
            if (!hang.isEmpty() && bike.startsWith(hang + "/")) { java.util.concurrent.locks.LockSupport.parkNanos(3_000_000_000L); return; }    // 통신이 끊긴 지역
            if (gen < newest.getOrDefault(bike, 0L)) { x.sendResponseHeaders(409, -1); return; }   // 지난 대여의 명령
            newest.put(bike, gen);
            if (done.putIfAbsent(id, gen) == null) moves.merge(bike, 1, Integer::sum);              // 처음 본 명령만 움직여요
            x.sendResponseHeaders(202, -1);
            if (confirm) later.schedule(() -> report(http, home, id, c.get("bike_id").asString(), gen, "UNLOCKED"), delay, TimeUnit.MILLISECONDS);
        } });
        // #endregion
        s.createContext("/lock", x -> { try (x) {                            // 이용자가 자전거를 잠갔을 때. ?command=C1&bike=B17&gen=8
            var q = new HashMap<String, String>(); for (var p : x.getRequestURI().getQuery().split("&")) q.put(p.split("=")[0], p.split("=")[1]);
            String said = report(http, home, q.get("command"), q.get("bike"), Long.parseLong(q.get("gen")), q.getOrDefault("result", "LOCKED"));
            byte[] b = said.getBytes(StandardCharsets.UTF_8); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b);
        } });
        s.createContext("/mode", x -> { try (x) {
            for (var p : new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).split("&")) {
                var kv = p.split("="); if (kv[0].equals("confirm")) confirm = kv[1].equals("on"); if (kv[0].equals("delay")) delay = Long.parseLong(kv[1]); if (kv[0].equals("hang")) hang = kv.length > 1 ? kv[1] : ""; }
            x.sendResponseHeaders(204, -1);
        } });
        s.createContext("/moves", x -> { try (x) {
            byte[] b = new TreeMap<>(moves).toString().getBytes(StandardCharsets.UTF_8); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b);
        } });
        s.createContext("/state", x -> { try (x) {                            // 자전거마다 마지막으로 따른 세대. 복구한 DB와 견줄 때 써요
            var all = new StringBuilder(); new TreeMap<>(newest).forEach((bike, gen) -> all.append(bike).append(' ').append(gen).append('\n'));
            byte[] b = all.toString().getBytes(StandardCharsets.UTF_8); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b);
        } });
        s.createContext("/notices", x -> { try (x) {                          // 모의 발송사. 같은 키는 한 통만 보내요
            String key = x.getRequestHeaders().getFirst("Idempotency-Key");
            if (key != null) { asked.incrementAndGet(); texts.add(key); }
            byte[] b = ("요청 " + asked + "번, 보낸 문자 " + texts.size() + "통").getBytes(StandardCharsets.UTF_8); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b);
        } });
        s.setExecutor(Executors.newCachedThreadPool()); s.start();
        System.out.println("모의 장치 " + s.getAddress().getPort());
    }

    static String report(HttpClient http, String home, String command, String bike, long gen, String result) {
        try {
            String body = "{\"command_id\":\"%s\",\"bike_id\":\"%s\",\"generation\":%d,\"result\":\"%s\"}".formatted(command, bike, gen, result);
            var mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec("lab-device-secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            var q = HttpRequest.newBuilder(URI.create(home + "/internal/device/reports")).header("Content-Type", "application/json")
                .header("X-Signature", HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)))).POST(HttpRequest.BodyPublishers.ofString(body)).build();
            var r = http.send(q, HttpResponse.BodyHandlers.ofString()); return r.statusCode() + " " + r.body();
        } catch (Exception e) { return "전하지 못함: " + e.getClass().getSimpleName(); }
    }
}
