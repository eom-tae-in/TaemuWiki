import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** 같은 앱에 결함을 하나씩 심고, 세 범위의 테스트가 무엇을 잡는지 봐요. java ScopeProbe.java */
public class ScopeProbe {
    enum Bug { 없음, 요금_600초_경계, 같은_키에_새_승인, 멱등_키_헤더를_안_읽음, JSON_이름이_다름 }

    static Bug bug;

    // ---- 앱: 요금 함수, 서비스, HTTP ----
    static long fee(long over) {
        if (over == 0) return 0;
        return 200 * (1 + (bug == Bug.요금_600초_경계 ? over : over - 1) / 600);
    }

    static final class Service {
        private final Map<String, String> byKey = new HashMap<>();
        private int next = 1;

        String approve(String key, String bike) {
            if (bike == null) return "400";
            if (key != null && byKey.containsKey(key) && bug != Bug.같은_키에_새_승인) return byKey.get(key);
            String id = "R" + next++;
            byKey.put(key, id);
            return id;
        }
    }

    static HttpServer serve(Service service) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var field = Pattern.compile('"' + (bug == Bug.JSON_이름이_다름 ? "bike_id" : "bikeId") + "\"\\s*:\\s*\"(\\w+)\"");
        server.createContext("/approvals", x -> {
            var m = field.matcher(new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String key = bug == Bug.멱등_키_헤더를_안_읽음 ? null : x.getRequestHeaders().getFirst("Idempotency-Key");
            byte[] body = service.approve(key, m.find() ? m.group(1) : null).getBytes();
            x.sendResponseHeaders(200, body.length);
            x.getResponseBody().write(body);
            x.close();
        });
        server.start();
        return server;
    }

    // ---- 테스트 셋: 실제로 이어 붙인 것이 점점 늘어나요 ----
    // #region tests
    static void function() {
        same(200L, fee(600));
        same(400L, fee(601));
    }

    static void service() {
        var service = new Service();
        String first = service.approve("k1", "B17");
        same(first, service.approve("k1", "B17"));
    }

    static void http() throws Exception {
        var server = serve(new Service());
        try {
            int port = server.getAddress().getPort();
            String url = "http://127.0.0.1:" + port + "/approvals";
            String first = post(url, "k1", "{\"bikeId\":\"B17\"}");
            same("R1", first);
            same(first, post(url, "k1", "{\"bikeId\":\"B17\"}"));
        } finally { server.stop(0); }
    }
    // #endregion

    static final HttpClient CLIENT = HttpClient.newHttpClient();
    static String post(String url, String key, String json) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url)).header("Idempotency-Key", key)
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString()).body();
    }

    static void same(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("기대 " + expected + ", 실제 " + actual);
    }

    interface Check { void run() throws Exception; }
    static String verdict(Check c) throws Exception {
        try { c.run(); return "통과"; } catch (AssertionError e) { return "실패(" + e.getMessage() + ")"; }
    }

    public static void main(String[] args) throws Exception {
        // 작은 응답을 모아 보내느라 40ms쯤 쉬는 기능을 꺼요. 켜 두면 HTTP 시간이 아니라 그 쉬는 시간을 재게 돼요
        System.setProperty("sun.net.httpserver.nodelay", "true");
        for (Bug b : Bug.values()) {
            bug = b;
            System.out.printf("%s | 함수 %s | 서비스 %s | HTTP %s%n", b.name().replace('_', ' '),
                    verdict(ScopeProbe::function), verdict(ScopeProbe::service), verdict(ScopeProbe::http));
        }
        bug = Bug.없음;
        time("함수", ScopeProbe::function);
        time("서비스", ScopeProbe::service);
        time("HTTP", ScopeProbe::http);
    }

    static void time(String name, Check c) throws Exception {
        for (int i = 0; i < 300; i++) c.run();                 // 준비 운동
        long start = System.nanoTime();
        for (int i = 0; i < 300; i++) c.run();
        System.out.printf("%s 한 번에 평균 %.4f ms%n", name, (System.nanoTime() - start) / 1e6 / 300);
    }
}
