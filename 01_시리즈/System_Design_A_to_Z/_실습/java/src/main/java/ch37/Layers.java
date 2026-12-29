package ch37;

import static lab.Lab.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 앱 → 대여 → 요금 → 결제사. 결제사가 고장 났어요. 저마다 세 번씩 해 보면 결제사는 몇 번 불릴까요? 진짜 HTTP예요. */
public class Layers {
    static final HttpClient http = HttpClient.newHttpClient();
    static HttpServer serve(com.sun.net.httpserver.HttpHandler h) throws Exception { var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setExecutor(Executors.newVirtualThreadPerTaskExecutor()); s.createContext("/", h); s.start(); return s; }
    static URI at(HttpServer s) { return URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/"); }

    // #region call
    /** tries번까지 불러요. 처음 한 번도 세요. */
    static boolean call(URI to, int tries, long waitMs) {
        for (int i = 1; i <= tries; i++) {
            try {
                var said = http.send(HttpRequest.newBuilder(to).build(),
                    HttpResponse.BodyHandlers.discarding());
                if (said.statusCode() == 200) return true;
                if (i < tries) Thread.sleep(waitMs);
            } catch (Exception e) { return false; }
        }
        return false;
    }
    // #endregion
    static void run(String name, int app, int ride, int fee) throws Exception {
        var hits = new AtomicInteger();
        var pay = serve(x -> { try (x) { hits.incrementAndGet(); Thread.sleep(50); x.sendResponseHeaders(503, -1); } catch (InterruptedException e) { throw new java.io.IOException(e); } });      // 50ms 걸려 실패
        var feeSrv = serve(x -> { try (x) { x.sendResponseHeaders(call(at(pay), fee, 100) ? 200 : 503, -1); } });
        var rideSrv = serve(x -> { try (x) { x.sendResponseHeaders(call(at(feeSrv), ride, 100) ? 200 : 503, -1); } });
        long t = System.nanoTime(); call(at(rideSrv), app, 100);
        say("%s결제사가 불린 횟수 %2d번, 이용자가 기다린 시간 %,5dms", pad(name, 26), hits.get(), (System.nanoTime() - t) / 10_000_000 * 10);
        pay.stop(0); feeSrv.stop(0); rideSrv.stop(0);
    }
    public static void main(String[] a) throws Exception {
        run("세 층이 저마다 세 번", 3, 3, 3); run("결제사 바로 앞에서만", 1, 1, 3); run("아무도 안 함", 1, 1, 1); System.exit(0);
    }
}
