package ch42;

import static kit.Kit.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import remote.RentalSide;

/** 이용자는 1초만 기다려요. 보상의 일은 세 단계, 단계마다 0.6초예요. 남은 시간을 함께 알려 주면 어떻게 될까요? */
public class TimeBudget {
    static final AtomicInteger steps = new AtomicInteger();
    //#region budget
    /** 보상 쪽. 남은 시간을 받았으면, 끝낼 수 없는 단계는 시작하지 않아요. */
    static boolean work(String left) {
        long end = left == null ? Long.MAX_VALUE
                : System.currentTimeMillis() + Long.parseLong(left);
        for (int i = 0; i < 3; i++) {
            if (System.currentTimeMillis() + 600 > end) return false;
            steps.incrementAndGet(); nap(600);
        }
        return true;
    }
    //#endregion
    public static void main(String[] args) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setExecutor(Executors.newCachedThreadPool());
        s.createContext("/", x -> { boolean ok = work(x.getRequestHeaders().getFirst("X-Time-Left-Ms")); try { x.sendResponseHeaders(ok ? 200 : 504, -1); } catch (Exception gone) { } x.close(); }); s.start();
        int[] w = {24, 24, 12}; row(w, "부르는 방법", "이용자가 받은 답", "답이 온 때", "보상이 한 일");
        for (boolean tell : new boolean[]{false, true}) {
            steps.set(0); var q = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/")).timeout(java.time.Duration.ofSeconds(1)); if (tell) q.header("X-Time-Left-Ms", "950");
            long t = System.nanoTime(); String got; try { got = "거절 " + RentalSide.HTTP.send(q.build(), HttpResponse.BodyHandlers.discarding()).statusCode(); } catch (HttpTimeoutException e) { got = "시간 초과(결과 모름)"; }
            String when = "%.1f초".formatted((System.nanoTime() - t) / 1e9); nap(1600); row(w, tell ? "남은 시간을 함께 보냄" : "그냥 부름", got, when, steps + "단계");
        }
        s.stop(0); System.exit(0);
    }
}
