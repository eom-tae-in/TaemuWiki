package ch23;

import static lab.Lab.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** 외부 서비스는 요청을 처리했는데 응답이 늦어 결과를 몰라요. 다시 부를 때 중복 방지 키가 있고 없고를 견줘요. */
public class Outside {
    static final List<String> receipts = new CopyOnWriteArrayList<>();
    static final Map<String, String> answered = new ConcurrentHashMap<>();       // 키 → 처음 했던 답

    public static void main(String[] args) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); server.setExecutor(Executors.newCachedThreadPool(r -> { var t = new Thread(r); t.setDaemon(true); return t; }));
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        server.createContext("/receipts", x -> {
            String body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), key = x.getRequestHeaders().getFirst("Idempotency-Key");
            // #region server
            String answer = key == null ? issue(body)                 // 부를 때마다 새로 발행
                    : answered.computeIfAbsent(key, k -> issue(body)); // 같은 키면 처음의 답을 그대로
            // #endregion
            try { if (calls.incrementAndGet() % 2 == 1) Thread.sleep(1500); } catch (InterruptedException e) { }      // 첫 응답은 늦어요
            byte[] out = answer.getBytes(StandardCharsets.UTF_8);
            try { x.sendResponseHeaders(200, out.length); x.getResponseBody().write(out); } catch (java.io.IOException gone) { } finally { x.close(); }
        });
        server.start();
        var uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/receipts");
        for (boolean withKey : new boolean[] {false, true}) {
            receipts.clear();
            say("%s", withKey ? "중복 방지 키 A:R1:RECEIPT를 함께 보냄" : "키 없이 보냄");
            for (int i = 1; i <= 2; i++) say("  %d번째 호출 → %s", i, call(uri, withKey));
            say("  실제로 발행된 영수증 %d장", receipts.size());
        }
        server.stop(0); System.exit(0);
    }
    static String issue(String ride) { receipts.add(ride); return "영수증 " + receipts.size() + "번"; }

    static String call(URI uri, boolean withKey) throws Exception {
        // #region client
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofMillis(500))
                .POST(HttpRequest.BodyPublishers.ofString("A:R1"));
        if (withKey) request.header("Idempotency-Key", "A:R1:RECEIPT");   // 다시 불러도 같은 이름
        // #endregion
        try { return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString()).body(); }
        catch (HttpTimeoutException e) { return "시간 초과. 됐는지 몰라요"; }
    }
}
