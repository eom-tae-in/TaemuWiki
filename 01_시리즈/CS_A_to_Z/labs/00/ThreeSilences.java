import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Executors;

/** 화면에는 똑같이 "응답 없음"이지만 서버 안은 서로 다른 세 가지 경우를 보여 준다. */
public class ThreeSilences {

    // region state
    /** 서버의 메모리에만 있는 장부. 프로그램이 끝나면 사라진다. */
    static class Ledger {
        private final Map<String, String> bikeState =
                new HashMap<>(Map.of("A/B17", "AVAILABLE"));
        // 멱등 키 → 승인 ID
        private final Map<String, String> approvalByKey = new LinkedHashMap<>();
        private int nextId = 1;

        // region approve
        synchronized String approve(String key, String bike) {
            String known = approvalByKey.get(key);
            // 같은 요청의 재전송: 처음 결과를 돌려준다
            if (known != null) return known;
            // 다른 요청이 이미 확보했다
            if (!"AVAILABLE".equals(bikeState.get(bike))) return null;
            bikeState.put(bike, "HELD");
            String id = "R" + nextId++;
            approvalByKey.put(key, id);
            return id;
        }
        // endregion approve
        synchronized String look() {
            return "자전거 " + bikeState.get("A/B17") + ", 승인 " + approvalByKey.size() + "건";
        }
    }
    // endregion

    static Ledger ledger;

    // region handler
    static void handle(HttpExchange ex) throws IOException {
        String key = ex.getRequestHeaders().getFirst("Idempotency-Key");
        // 실습용: 어디서 멈출지 고른다
        String mode = ex.getRequestHeaders().getFirst("X-Lab-Mode");
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String bike = "A/" + body.replaceAll(".*\"bike_id\"\\s*:\\s*\"([^\"]+)\".*", "$1");

        // 처리하지 않고 멈춘다
        if ("stop-before".equals(mode)) { sleep(1500); ex.close(); return; }
        // 처리가 오래 걸린다
        if ("slow".equals(mode)) sleep(600);
        String id = ledger.approve(key, bike);
        // 처리했지만 답하지 못한다
        if ("stop-after".equals(mode)) { sleep(1500); ex.close(); return; }

        String answer = id == null
                ? "{\"error\":\"BIKE_UNAVAILABLE\"}"
                : "{\"approval_id\":\"%s\",\"bike_id\":\"%s\",\"state\":\"HELD\"}".formatted(id, bike.substring(2));
        byte[] out = answer.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(id == null ? 409 : 201, out.length);
        ex.getResponseBody().write(out);
        ex.close();
    }
    // endregion

    static String send(HttpClient client, int port, String mode) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/v1/tenants/A/rental-approvals"))
                .timeout(Duration.ofMillis(300))
                .header("Content-Type", "application/json").header("Idempotency-Key", "k1").header("X-Lab-Mode", mode)
                .POST(HttpRequest.BodyPublishers.ofString("{\"bike_id\":\"B17\"}")).build();
        try {
            HttpResponse<String> r = client.send(req, HttpResponse.BodyHandlers.ofString());
            return r.statusCode() + " " + r.body();
        } catch (HttpTimeoutException e) { return "응답 없음 (" + e.getMessage() + ")"; }
    }

    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/tenants/A/rental-approvals", ThreeSilences::handle);
        var pool = Executors.newCachedThreadPool(); server.setExecutor(pool); server.start();
        int port = server.getAddress().getPort();
        try (HttpClient client = HttpClient.newHttpClient()) {
            for (String mode : List.of("stop-before", "stop-after", "slow")) {
                ledger = new Ledger();
                System.out.println("[" + mode + "]");
                System.out.println("  첫 요청에서 화면이 본 것   : " + send(client, port, mode));
                System.out.println("  바로 그때 서버 장부        : " + ledger.look());
                sleep(500);
                System.out.println("  0.5초 뒤 서버 장부         : " + ledger.look());
                System.out.println("  같은 k1로 다시 보낸 결과   : " + send(client, port, "normal"));
                System.out.println("  마지막 서버 장부           : " + ledger.look());
            }
        }
        server.stop(0); pool.shutdownNow();
    }
}
