import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 같은 "대여 승인 + 통계 +1"을 세 가지로 연결해요. 통계는 정말 다른 프로세스로 띄우고, 느리게 하거나 죽여요.
 * 승인 자체의 저장은 5ms 잠들기로 흉내 내요. 연결 방식에 따른 차이만 보려는 거예요.
 */
public class TwoDesigns {
    enum Link { SAME_PROCESS, SYNC_HTTP, ASYNC_EVENT }
    static final int REQUESTS = 100, USERS = 10;
    static final HttpClient HTTP = HttpClient.newHttpClient();

    static HttpResponse<String> call(int port, String path) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofMillis(500)).build(),
            HttpResponse.BodyHandlers.ofString());
    }

    // region approve
    static class Rental {
        final Link link; final int statsPort;
        final AtomicInteger localStats = new AtomicInteger();                    // 한 프로세스일 때의 통계
        final LinkedBlockingQueue<String> outbox = new LinkedBlockingQueue<>();  // 13번의 아웃박스를 흉내 낸 줄
        Rental(Link link, int statsPort) { this.link = link; this.statsPort = statsPort; }

        void approve(String eventId) throws Exception {
            Thread.sleep(5);                                                     // 승인을 저장하는 시간
            switch (link) {
                case SAME_PROCESS -> localStats.incrementAndGet();               // 메서드 호출
                case SYNC_HTTP -> call(statsPort, "/add?" + eventId);            // 답을 기다려요. 실패하면 승인도 실패
                case ASYNC_EVENT -> outbox.add(eventId);                         // 적어 두고 바로 답해요
            }
        }

        void relay() {                                                           // 따로 도는 발행기. 될 때까지 다시 보내요
            while (true) {
                try {
                    String e = outbox.peek();
                    if (e == null) { Thread.sleep(2); continue; }
                    call(statsPort, "/add?" + e);
                    outbox.remove();
                } catch (InterruptedException e) { return; } catch (Exception e) { try { Thread.sleep(50); } catch (InterruptedException x) { return; } }
            }
        }
    }
    // endregion

    static Process stats(int port, int delayMs) throws Exception {
        Process p = new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(), "-cp", System.getProperty("java.class.path"),
            "TwoDesigns", "stats", "" + port, "" + delayMs).start();
        for (int i = 0; i < 100; i++) try { call(port, "/count"); break; } catch (Exception e) { Thread.sleep(50); }
        return p;
    }

    static void statsServer(int port, int delayMs) throws Exception {
        Set<String> seen = ConcurrentHashMap.newKeySet();                        // 같은 이벤트는 한 번만 세요
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", ex -> {
            if (ex.getRequestURI().getPath().equals("/add")) {
                try { Thread.sleep(delayMs); } catch (InterruptedException e) { return; }
                seen.add(ex.getRequestURI().getQuery());
            }
            byte[] b = ("" + seen.size()).getBytes();
            ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close();
        });
        s.start();
    }

    static void run(String name, Link link, int port, boolean canCatchUp) throws Exception {
        Rental r = new Rental(link, port);
        Thread relay = Thread.ofVirtual().start(r::relay);
        AtomicInteger ok = new AtomicInteger(), id = new AtomicInteger();
        List<Long> times = Collections.synchronizedList(new ArrayList<>());
        try (var pool = Executors.newFixedThreadPool(USERS)) {
            for (int i = 0; i < REQUESTS; i++) pool.submit(() -> {
                long t = System.nanoTime();
                try { r.approve(name + id.incrementAndGet()); ok.incrementAndGet(); } catch (Exception e) { /* 실패로 셈 */ }
                times.add((System.nanoTime() - t) / 1_000_000);
            });
        }
        Collections.sort(times);
        String after = link == Link.SAME_PROCESS ? "통계 " + r.localStats.get() : "아직 못 보낸 이벤트 " + r.outbox.size();
        if (link == Link.ASYNC_EVENT && canCatchUp) {                            // 통계가 따라잡을 때까지 재요
            long t = System.nanoTime();
            while (!r.outbox.isEmpty()) Thread.sleep(1);
            after += ", " + (System.nanoTime() - t) / 1_000_000 + "ms 뒤 통계 " + call(port, "/count").body();
        }
        System.out.printf("  %-12s 성공 %3d/%d   중앙값 %3dms   가장 느린 것 %3dms   %s%n",
            switch (link) { case SAME_PROCESS -> "한 프로세스"; case SYNC_HTTP -> "동기 호출"; case ASYNC_EVENT -> "비동기 이벤트"; },
            ok.get(), REQUESTS, times.get(REQUESTS / 2), times.getLast(), link == Link.SYNC_HTTP ? "" : after);
        relay.interrupt();
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 3) { statsServer(Integer.parseInt(args[1]), Integer.parseInt(args[2])); return; }
        int port = 18014;
        for (int delay : new int[] {1, 300, -1}) {
            System.out.println(delay < 0 ? "[통계 서비스가 죽어 있음]" : delay > 1 ? "[통계 서비스가 느림: 300ms]" : "[모두 정상]");
            for (Link link : Link.values()) {
                Process p = link == Link.SAME_PROCESS || delay < 0 ? null : stats(port, delay);
                run("e", link, port, delay == 1);
                if (p != null) { p.destroy(); p.waitFor(); }
            }
        }
        System.exit(0);
    }
}
