import com.sun.net.httpserver.*;
import java.net.*;
import java.util.concurrent.Executors;

/** 상대 서버. /  /slow?ms=3000  /status?code=503  /big?kb=100  /set?ms=50(그 뒤의 모든 답을 늦춰요)  /approve?ms=3000(늦게 승인하고 적어요)  /drip?n=5(1초에 한 글자씩)   java Door [포트=8080] [주소=0.0.0.0] */
class Door {
    static volatile int late = 0;
    static final java.util.concurrent.atomic.AtomicInteger paid = new java.util.concurrent.atomic.AtomicInteger();
    static void say(String m) { System.out.println(java.time.LocalTime.now().withNano(0) + "  " + m); }
    public static void main(String[] a) throws Exception {
        int port = a.length > 0 ? Integer.parseInt(a[0]) : 8080;
        var s = HttpServer.create(new InetSocketAddress(a.length > 1 ? a[1] : "0.0.0.0", port), 0);
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", x -> {
            String q = x.getRequestURI().getQuery(); int n = q == null ? 0 : Integer.parseInt(q.replaceAll("\\D", ""));
            if (x.getRequestURI().getPath().equals("/set")) late = n;
            String path = x.getRequestURI().getPath();
            if (path.equals("/drip")) { int sent = 0; x.sendResponseHeaders(200, n); try (var o = x.getResponseBody()) { for (; sent < n; sent++) { Thread.sleep(1000); o.write('.'); o.flush(); } } catch (InterruptedException e) { } catch (java.io.IOException e) { say((sent + 1) + "번째 글자를 못 보냈어요: " + e); throw e; } return; }
            int code = path.equals("/status") ? n : 200;
            byte[] body = x.getRequestURI().getPath().equals("/big") ? new byte[n * 1024] : "ok\n".getBytes();
            try { Thread.sleep(x.getRequestURI().getPath().equals("/slow") || path.equals("/approve") ? n : x.getRequestURI().getPath().equals("/set") ? 0 : late); } catch (InterruptedException e) { }
            if (path.equals("/approve")) say("승인 " + paid.incrementAndGet() + "번째");
            try { x.sendResponseHeaders(code, body.length); try (var o = x.getResponseBody()) { o.write(body); } }
            catch (java.io.IOException e) { say("답을 못 보냈어요: " + e); throw e; }
        });
        s.start(); System.out.println(port + "을 열었어요");
    }
}
