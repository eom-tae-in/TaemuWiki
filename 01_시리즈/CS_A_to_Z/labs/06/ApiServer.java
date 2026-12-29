import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.KeyStore;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;

/** 네트워크 실습용 대여 서버예요. 승인 기록은 메모리에만 있어요. */
public class ApiServer {
    static final Map<String, String> approvals = new ConcurrentHashMap<>();   // 멱등 키 → 승인 번호. DB 대신 써요

    // region rental
    static void rental(HttpExchange ex) throws IOException {
        String key = ex.getRequestHeaders().getFirst("Idempotency-Key");
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String bike = body.replaceAll(".*\"bike_id\"\\s*:\\s*\"([^\"]+)\".*", "$1");     // 실습용 간이 해석
        boolean first = approvals.putIfAbsent(key, "R" + (approvals.size() + 1)) == null;   // "커밋"
        log("커밋됨 " + bike + " key=" + key + " → " + approvals.get(key) + (first ? " (새 승인)" : " (이미 있던 결과)") + ", 승인 " + approvals.size() + "건, 본문 " + body.length() + "글자");
        if ("lost".equals(ex.getRequestHeaders().getFirst("X-Lab")) && first) {
            log("응답을 보내지 않고 연결을 닫음");                                       // T2: 응답 유실을 흉내
            ex.close();
            return;
        }
        send(ex, 201, "{\"approval_id\":\"" + approvals.get(key) + "\",\"bike_id\":\"" + bike + "\",\"state\":\"HELD\"}");
    }
    // endregion

    // region cache
    static void station(HttpExchange ex) throws IOException {
        String body = "{\"station\":\"S01\",\"bikes\":7}", tag = "\"v7\"";
        ex.getResponseHeaders().set("ETag", tag);                     // 이 내용의 버전표
        ex.getResponseHeaders().set("Cache-Control", "max-age=5");    // 5초 동안은 다시 묻지 않아도 돼요
        if (tag.equals(ex.getRequestHeaders().getFirst("If-None-Match"))) {
            ex.sendResponseHeaders(304, -1);                          // 바뀌지 않았으니 본문은 안 보내요
            ex.close();
        } else send(ex, 200, body);
    }
    // endregion

    static void send(HttpExchange ex, int status, String json) throws IOException {
        byte[] b = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, b.length);
        try (OutputStream out = ex.getResponseBody()) { out.write(b); }
    }

    static void log(String s) { System.out.println("[server] " + s); }

    public static void main(String[] args) throws Exception {
        HttpServer http = HttpServer.create(new InetSocketAddress(8080), 50);
        routes(http);
        if (args.length > 0) {                                        // 인증서가 있으면 HTTPS도 열어요
            KeyStore ks = KeyStore.getInstance("PKCS12");
            try (InputStream in = Files.newInputStream(Path.of(args[0]))) { ks.load(in, "changeit".toCharArray()); }
            KeyManagerFactory kmf = KeyManagerFactory.getInstance("PKIX");
            kmf.init(ks, "changeit".toCharArray());
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(kmf.getKeyManagers(), null, null);
            HttpsServer https = HttpsServer.create(new InetSocketAddress(8443), 50);
            https.setHttpsConfigurator(new HttpsConfigurator(ctx));
            routes(https);
        }
        log("준비됨");
    }

    static void routes(HttpServer s) {
        s.createContext("/v1/tenants/A/rental-approvals", ApiServer::rental);
        s.createContext("/stations/S01", ApiServer::station);
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.start();
    }
}
