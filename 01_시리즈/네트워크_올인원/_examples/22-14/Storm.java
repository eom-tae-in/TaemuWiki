import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 대여(rental → pay → point)와 목록(rental만)을 함께 부르며, 도중에 적립을 고장 냈다가 고쳐요.
 *  java Storm.java 고장설정 고칠설정 [줄 간격 ms]     예: java Storm.java work=10000 work=50 */
class Storm {
    static final int RATE = 30, SECS = 34, FROM = 4, TO = 14, WAIT = 2000;       // 초당 30번씩, 4초에 고장, 14초에 고침, 손님은 2초 기다림
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    static String get(String url, int ms) throws Exception {
        var r = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(ms)).header("X-Left-Ms", "" + ms).build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new Exception("" + r.statusCode());
        return r.body();
    }
    static String busy(String host) { try { return get("http://" + host + ":8080/now", 1000).trim(); } catch (Exception e) { return "- -"; } }

    public static void main(String[] a) throws Exception {
        int every = a.length > 2 ? Integer.parseInt(a[2]) : 2000, rows = SECS * 1000 / every;
        var rent = new AtomicIntegerArray(rows); var list = new AtomicIntegerArray(rows); var now = new String[rows][];
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            long start = System.nanoTime(); boolean broke = false, fixed = false; int seen = -1;
            for (int i = 0; i < RATE * SECS; i++) {
                long left = start + i * 1_000_000_000L / RATE - System.nanoTime();
                if (left > 0) Thread.sleep(Duration.ofNanos(left));
                int ms = i * 1000 / RATE, row = ms / every;
                if (!broke && ms >= FROM * 1000) { broke = true; pool.submit(() -> get("http://point:8080/set?" + a[0], 1000)); }
                if (!fixed && ms >= TO * 1000) { fixed = true; pool.submit(() -> get("http://point:8080/set?" + a[1], 1000)); }
                if (row != seen) { seen = row; pool.submit(() -> now[row] = new String[]{busy("point"), busy("pay"), busy("rental")}); }
                pool.submit(() -> { try { get("http://rental:8080/", WAIT); rent.incrementAndGet(row); } catch (Exception e) { } });
                pool.submit(() -> { try { get("http://rental:8080/list", WAIT); list.incrementAndGet(row); } catch (Exception e) { } });
            }
        }
        System.out.println("            일하는 스레드(줄)               성공 %\n  시각      적립      결제      대여     대여  목록");
        int each = RATE * every / 1000;
        for (int r = 0; r < rows; r++) {
            var s = new StringBuilder(String.format("%5.1f초", r * every / 1000.0));
            for (String n : now[r]) { var p = n.split(" "); s.append(String.format("%10s", p[0] + (p[1].equals("0") ? "" : "(" + p[1] + ")"))); }
            System.out.println(s + String.format("%8d%6d", rent.get(r) * 100 / each, list.get(r) * 100 / each));
        }
        int in = 0, inL = 0; for (int r = FROM * 1000 / every; r < TO * 1000 / every; r++) { in += rent.get(r); inL += list.get(r); }
        int total = RATE * (TO - FROM), back = rows; while (back > 0 && list.get(back - 1) >= each * 95 / 100 && rent.get(back - 1) >= each * 95 / 100) back--;
        System.out.println("고장 10초 동안 대여 " + in * 100 / total + "%, 목록 " + inL * 100 / total + "%   고친 뒤 정상까지 " + Math.max(0, back * every / 1000 - TO) + "초");
    }
}
