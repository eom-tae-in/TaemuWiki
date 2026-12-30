import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** 알림을 보내는 결제 회사예요.  java Pay.java 주문번호 상태[,상태…] [고칠 점]
 *  고칠 점: tamper 서명한 뒤 금액을 바꿔요 / old 10분 전 것을 다시 보내요 / lose 첫 알림의 첫 시도를 잃어요 / once 다시 보내지 않아요 */
public class Pay {
    static final String TO = "http://api.example.com:8080/hooks/payment";
    static final byte[] KEY = Base64.getDecoder().decode("bGFiLW9ubHktc2VjcmV0LWZvci1zdHVkeS0yMDI2");
    static final HttpClient http = HttpClient.newHttpClient();
    static final long start = System.nanoTime();
    static volatile String now = "waiting";

    public static void main(String[] a) throws Exception {
        int order = Integer.parseInt(a[0]);
        var how = Set.of(a).size() == a.length ? Set.of(a) : Set.<String>of();
        var api = HttpServer.create(new InetSocketAddress(9000), 0);          // 지금 상태를 물어볼 수 있는 API
        api.createContext("/payments/", x -> { byte[] b = ("{\"state\":\"" + now + "\"}").getBytes();
            x.getResponseHeaders().add("Content-Type", "application/json"); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close(); });
        api.start();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            int n = 0;
            for (String state : a[1].split(",")) {
                int number = ++n; now = state;
                pool.submit(() -> { deliver("msg_" + order + "_" + number, order, state, number, how); return null; });
                Thread.sleep(300);
            }
        }
        Thread.sleep(500); api.stop(0);
    }

    static void deliver(String id, int order, String state, int number, Set<String> how) throws Exception {
        String body = "{\"type\":\"payment." + state + "\", \"data\":{\"order\":" + order + ", \"amount\":1500}}";
        for (int attempt = 1, wait = 1; attempt <= 4; attempt++, wait *= 2) {
            if (how.contains("lose") && number == 1 && attempt == 1) say(id, state, attempt, "가다가 잃음");
            else {
                long at = Instant.now().getEpochSecond() - (how.contains("old") ? 600 : 0);     // 보낼 때마다 새 시각, 새 서명
                var mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(KEY, "HmacSHA256"));
                String sign = "v1," + Base64.getEncoder().encodeToString(mac.doFinal((id + "." + at + "." + body).getBytes(StandardCharsets.UTF_8)));
                String sent = how.contains("tamper") ? body.replace("1500", "1") : body;
                String result;
                try {
                    var r = http.send(HttpRequest.newBuilder(URI.create(TO)).timeout(Duration.ofSeconds(2))
                        .header("Content-Type", "application/json").header("webhook-id", id).header("webhook-timestamp", "" + at)
                        .header("webhook-signature", sign).POST(HttpRequest.BodyPublishers.ofString(sent)).build(), HttpResponse.BodyHandlers.discarding());
                    result = "" + r.statusCode();
                } catch (HttpTimeoutException e) { result = "2초 안에 답이 없음"; } catch (java.io.IOException e) { result = "연결 실패"; }
                say(id, state, attempt, result);
                if (result.startsWith("2") && result.length() == 3 || how.contains("once")) return;
            }
            if (attempt < 4) Thread.sleep(wait * 1000L);
        }
    }

    static synchronized void say(String id, String state, int attempt, String result) {
        System.out.printf("%5.1f초  %s %-8s  시도 %d  %s%n", (System.nanoTime() - start) / 1e9, id, state, attempt, result);
    }
}
