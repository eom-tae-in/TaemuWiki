import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import com.sun.net.httpserver.HttpServer;

/** 22-05 ⑪ 요청 timeout 300ms, 헤더는 바로·본문은 1.5초 뒤 — JDK 25와 26 이상에서 똑같이 돌려 비교해요. */
public class TimeoutBody {
    public static void main(String[] args) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/", ex -> {
            ex.sendResponseHeaders(200, 0);
            var out = ex.getResponseBody();
            out.write("앞 ".getBytes("UTF-8"));
            out.flush();
            try { Thread.sleep(1500); } catch (InterruptedException e) { }
            try (out) { out.write("뒤".getBytes("UTF-8")); } catch (java.io.IOException e) { }
        });
        s.start();
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/")).timeout(Duration.ofMillis(300)).build();
        try (HttpClient c = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
            for (String kind : new String[] {"ofString", "ofInputStream"}) {
                long t = System.nanoTime();
                String r;
                try {
                    if (kind.equals("ofString")) r = "200 \"" + c.send(req, BodyHandlers.ofString()).body() + "\"";
                    else try (var in = c.send(req, BodyHandlers.ofInputStream()).body()) { r = "200 \"" + new String(in.readAllBytes(), "UTF-8") + "\""; }
                } catch (Exception e) {
                    r = e.getClass().getSimpleName() + ": " + e.getMessage() + (e.getCause() == null ? "" : " (원인 " + e.getCause().getClass().getSimpleName() + ")");
                }
                System.out.println("  JDK " + Runtime.version().feature() + " " + kind + " → " + r + " (" + (System.nanoTime() - t) / 1_000_000 + " ms)");
            }
        }
        s.stop(0);
    }
}
