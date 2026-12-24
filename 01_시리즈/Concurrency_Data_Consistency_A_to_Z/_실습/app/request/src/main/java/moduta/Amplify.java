package moduta;

import static moduta.Each.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 앱 → 문지기 → 승인 서비스 → 자물쇠 서비스. 맨 끝이 계속 실패할 때, 층마다 다시 하면 몇 번 부를까요? */
class Amplify {
    static final HttpClient http = HttpClient.newHttpClient();
    static final List<String> LAYERS = List.of("문지기", "승인 서비스", "자물쇠 서비스");

    // #region call
    static int call(URI next, int tries) throws Exception {
        for (int i = 1; ; i++) {
            int status = http.send(HttpRequest.newBuilder(next).build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status < 500 || i == tries) return status;
        }
    }
    // #endregion

    /** tries: 앱, 문지기, 승인 서비스가 저마다 몇 번까지 부르나 */
    static void run(int... tries) throws Exception {
        var counts = new ArrayList<AtomicInteger>(); var servers = new ArrayList<HttpServer>(); URI next = null;
        for (int i = 2; i >= 0; i--) {
            var count = new AtomicInteger(); counts.addFirst(count); URI below = next; int layer = i;
            var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 50);
            server.createContext("/", x -> {
                count.incrementAndGet(); int status = 503;                     // 맨 끝은 늘 실패해요
                try { if (below != null) status = call(below, tries[layer + 1]); } catch (Exception e) { throw new IllegalStateException(e); }
                x.sendResponseHeaders(status, -1); x.close();
            });
            server.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()); server.start(); servers.add(server);
            next = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/");
        }
        int status = call(next, tries[0]);
        say("앱 %d번 × 문지기 %d번 × 승인 서비스 %d번: 문지기 %s, 승인 서비스 %s, 자물쇠 서비스 %s번 불림. 손님이 본 것 %d", tries[0], tries[1], tries[2], counts.get(0), counts.get(1), counts.get(2), status);
        must(counts.get(2).get() == tries[0] * tries[1] * tries[2], "곱이어야 해요");
        servers.forEach(s -> s.stop(0));
    }
    public static void main(String[] args) throws Exception {
        run(1, 1, 1); run(3, 3, 3); run(3, 1, 1); run(1, 1, 3);
        System.exit(0);
    }
}
