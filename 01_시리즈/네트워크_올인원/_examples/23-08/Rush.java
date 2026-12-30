import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** java Rush.java 초   초마다 대여 50건과 요금표 10건을 물어요. 2초마다 5초 안에 답이 온 것을 세요 */
class Rush {
    static class Tally { final AtomicInteger sent = new AtomicInteger(), ok = new AtomicInteger(), bad = new AtomicInteger(); }
    public static void main(String[] a) throws Exception {
        int secs = Integer.parseInt(a[0]), wide = 2; var web = HttpClient.newHttpClient();
        var rent = new Tally[secs / wide]; var price = new Tally[secs / wide]; for (int i = 0; i < rent.length; i++) { rent[i] = new Tally(); price[i] = new Tally(); }
        long start = System.nanoTime();
        for (int i = 0; i < secs * 50; i++) {
            int slot = i / 50 / wide; ask(web, "POST", "/rent/" + i % 7, rent[slot]); if (i % 5 == 0) ask(web, "GET", "/price", price[slot]);
            long left = start + (i + 1) * 20_000_000L - System.nanoTime(); if (left > 0) TimeUnit.NANOSECONDS.sleep(left);
        }
        Thread.sleep(5500); System.out.println("  보낸 때     대여 성공   요금표 성공");
        for (int i = 0; i < rent.length; i++) System.out.printf("%2d~%2d초  %7s %9s%n", i * wide, (i + 1) * wide, rent[i].ok + "/" + rent[i].sent, price[i].ok + "/" + price[i].sent);
        System.exit(0);
    }
    static void ask(HttpClient web, String how, String path, Tally t) {
        t.sent.incrementAndGet();
        web.sendAsync(HttpRequest.newBuilder(URI.create("http://localhost:8080" + path)).timeout(Duration.ofSeconds(5)).method(how, HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString())
           .whenComplete((r, e) -> { if (e == null && r.statusCode() == 200) t.ok.incrementAndGet(); else t.bad.incrementAndGet(); });
    }
}
