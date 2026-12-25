package ch35;

import static kit.Kit.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.HashMap;
import java.util.Map;

/** 바깥 포인트 회사가 지급하고 답을 보내기 직전에 연결이 끊겨요. 우리는 다시 보내요. 로컬 모의 서버예요. */
public class OutsidePay {
    static int paid, asks; static final Map<String, String> seen = new HashMap<>();

    static HttpServer partner() throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/pay", x -> {
            String key = x.getRequestHeaders().getFirst("Idempotency-Key"); x.getRequestBody().readAllBytes(); asks++;
            if (key == null || !seen.containsKey(key)) { paid += 200; if (key != null) seen.put(key, "지급됨"); }
            if (asks == 1) { x.close(); return; }                        // 지급은 했는데 답이 사라져요
            byte[] b = "지급됨".getBytes("UTF-8"); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close();
        });
        s.start(); return s;
    }
    //#region retry
    static String pay(HttpClient http, URI to, String key) throws Exception {
        for (int i = 1; ; i++) {
            var q = HttpRequest.newBuilder(to)
                    .POST(HttpRequest.BodyPublishers.ofString("U1 200"));
            if (key != null) q.header("Idempotency-Key", key);
            try { return http.send(q.build(), BodyHandlers.ofString()).body(); }
            catch (java.io.IOException noAnswer) { if (i == 3) throw noAnswer; }
        }
    }
    //#endregion
    public static void main(String[] args) throws Exception {
        int[] w = {34, 14, 16, 12}; row(w, "보내는 방법", "보낸 횟수", "우리가 받은 답", "실제 지급");
        for (String key : new String[]{null, "A-R1-RETURN"}) {
            paid = asks = 0; seen.clear(); var s = partner();
            String got = pay(HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build(), URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/pay"), key); s.stop(0);
            row(w, key == null ? "그냥 다시" : "같은 요청 번호로 다시", asks + "번", got, paid + "점");
        }
    }
}
