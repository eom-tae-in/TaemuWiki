import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;

/** 추천 서버. DB 연결 20개를 나눠 써요. 추천은 1.2초, 재고는 0.005초 걸려요 */
class Reco {
    static final Semaphore db = new Semaphore(20, true);
    static final LongAdder seen = new LongAdder();

    static void work(HttpExchange x, long ms) throws java.io.IOException {
        long t0 = System.nanoTime();
        try {
            db.acquire();
            try { Thread.sleep(ms); } finally { db.release(); }
            x.sendResponseHeaders(200, 2);
            x.getResponseBody().write("ok".getBytes());
        } catch (InterruptedException e) { throw new RuntimeException(e); }
        finally {
            if (ms > 100) System.out.printf("GET %s %d %dms%n", x.getRequestURI(), x.getResponseCode(), (System.nanoTime() - t0) / 1_000_000);
            x.close();
        }
    }

    public static void main(String[] a) throws Exception {
        var s = HttpServer.create(new InetSocketAddress(8080), 1024);
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/reco", x -> { seen.increment(); work(x, 1200); });
        s.createContext("/stock", x -> work(x, 5));
        s.createContext("/seen", x -> { var b = String.valueOf(seen.sum()).getBytes(); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close(); });
        s.start();
        System.out.println("켜짐");
    }
}
