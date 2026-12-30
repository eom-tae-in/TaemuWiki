import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 대여 서버. 손님이 1초에 10명 와요. 손님마다 추천 서버를 부르고, 실패하면 정한 만큼 더 불러요.
 *  켜진 채로 설정을 바꿔요: 8081번에 /set?timeout=1000&retry=2 */
class Shop {
    static volatile int timeout = 3000, retry = 2;
    static final HttpClient http = HttpClient.newHttpClient();
    static final AtomicInteger guests = new AtomicInteger(), ok = new AtomicInteger(), done = new AtomicInteger();
    static volatile long stock;

    static String get(String path, int ms) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://reco:8080" + path)).timeout(Duration.ofMillis(ms)).build(), BodyHandlers.ofString()).body();
    }

    static void guest() {
        guests.incrementAndGet();
        for (int i = 0; i <= retry; i++)
            try { get("/reco", timeout); ok.incrementAndGet(); break; }
            catch (Exception e) { if (i == retry) System.err.println("추천 실패: " + e + ", 부른 횟수 " + (i + 1)); }
        done.incrementAndGet();
    }

    static long seen() { try { return Long.parseLong(get("/seen", 1000)); } catch (Exception e) { return 0; } }

    public static void main(String[] a) throws Exception {
        var s = HttpServer.create(new InetSocketAddress(8081), 10);
        s.createContext("/set", x -> {
            for (var kv : x.getRequestURI().getQuery().split("&")) {
                int v = Integer.parseInt(kv.split("=")[1]);
                if (kv.startsWith("timeout")) timeout = v; else retry = v;
            }
            x.sendResponseHeaders(200, -1); x.close();
        });
        s.start();
        var pool = Executors.newVirtualThreadPerTaskExecutor();
        var clock = Executors.newScheduledThreadPool(2);
        clock.scheduleAtFixedRate(() -> pool.submit(Shop::guest), 0, 100, TimeUnit.MILLISECONDS);
        clock.scheduleAtFixedRate(() -> pool.submit(() -> { long t = System.nanoTime(); get("/stock", 60_000); stock = (System.nanoTime() - t) / 1_000_000; return 0; }), 0, 500, TimeUnit.MILLISECONDS);
        long before = seen();
        for (int sec = 0; ; sec += 4) {
            Thread.sleep(4000);
            long now = seen(); int g = guests.getAndSet(0), d = done.getAndSet(0), o = ok.getAndSet(0);
            System.out.printf("%3d초  시간 %d 재시도 %d  손님 %2d  받은 부름 %3d  추천 성공 %3d%%  재고 화면 %dms%n",
                sec, timeout, retry, g, Math.max(0, now - before), d == 0 ? 0 : 100 * o / d, stock);
            before = now;
        }
    }
}
