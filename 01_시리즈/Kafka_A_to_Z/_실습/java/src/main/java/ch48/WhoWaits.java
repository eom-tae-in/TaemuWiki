package ch48;

import static lab.Lab.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.sql.Connection;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import lab.*;

/** 반납 뒤의 네 가지 일을 그 자리에서 부를 때와, 편지함에 적고 나중에 할 때. Kafka는 쓰지 않아요. */
public class WhoWaits {
    static final List<String> SERVICES = List.of("보상", "통계", "지도", "알림"); static final int N = 20;
    static final HttpClient http = HttpClient.newHttpClient();

    /** 20ms 걸리는 이웃 서비스. 느리게 하거나 끌 수 있어요. */
    static class Service {
        final int port; final Set<String> done = ConcurrentHashMap.newKeySet(); volatile int wait = 20; HttpServer server;
        Service() throws Exception { try (var s = new ServerSocket(0)) { port = s.getLocalPort(); } up(); }
        void up() throws Exception {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0); server.setExecutor(Executors.newCachedThreadPool(r -> { var t = new Thread(r); t.setDaemon(true); return t; }));
            server.createContext("/", x -> { try { Thread.sleep(wait); done.add(x.getRequestURI().getPath()); x.sendResponseHeaders(200, -1); } catch (InterruptedException e) { } finally { x.close(); } }); server.start();
        }
        void down() { server.stop(0); }
        void call(String ride) throws Exception { if (http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/" + ride)).timeout(Duration.ofSeconds(1)).build(), HttpResponse.BodyHandlers.discarding()).statusCode() != 200) throw new IllegalStateException(); }
    }
    interface Way { void giveBack(Pg pg, String ride, Map<String, Service> all) throws Exception; }

    // #region strict
    /** 하나라도 안 되면 반납을 취소해요. */
    static void strict(Pg pg, String ride, Map<String, Service> all)
            throws Exception {
        pg.tx(db -> {
            Returns.giveBack(db, "A", ride);
            for (var s : all.values()) s.call(ride);         // 답을 모두 기다려요
            return null;
        });
    }
    // #endregion
    // #region loose
    /** 안 되는 것은 넘어가요. */
    static void loose(Pg pg, String ride, Map<String, Service> all)
            throws Exception {
        pg.tx(db -> Returns.giveBack(db, "A", ride));
        for (var s : all.values())
            try { s.call(ride); } catch (Exception skipped) { }
    }
    // #endregion
    // #region later
    /** 할 일을 반납과 함께 적어 두고, 손님에게는 바로 답해요. */
    static void later(Pg pg, String ride, Map<String, Service> all)
            throws Exception {
        pg.tx(db -> {
            Returns.giveBack(db, "A", ride);
            for (String name : all.keySet())
                Returns.put(db, name, name + ride, "A:" + ride, ride);
            return null;
        });
    }
    // #endregion

    /** 서비스마다 하나씩 도는 일꾼. 안 되면 조금 뒤에 다시 해요. */
    static void worker(Pg pg, String name, Service s) {
        while (!Thread.currentThread().isInterrupted()) try {
            var next = pg.rows("SELECT body FROM outbox WHERE topic = ? AND sent_at IS NULL ORDER BY seq LIMIT 1", name);
            if (next.isEmpty()) { Thread.sleep(10); continue; }
            s.call(next.get(0)); pg.run("UPDATE outbox SET sent_at = now() WHERE topic = ? AND body = ?", name, next.get(0));
        } catch (InterruptedException e) { return; } catch (Exception e) { try { Thread.sleep(100); } catch (InterruptedException x) { return; } }
    }

    static void one(String name, Way way, String trouble) throws Exception {
        try (var pg = new Pg("waits", "returns"); var crew = Executors.newFixedThreadPool(4)) {
            var all = new LinkedHashMap<String, Service>(); for (String s : SERVICES) all.put(s, new Service());
            for (int i = 0; i < N; i++) Returns.rent(pg, "A", "R" + i);
            for (var e : all.entrySet()) { e.getValue().call("warm"); e.getValue().done.clear(); crew.submit(() -> worker(pg, e.getKey(), e.getValue())); }
            if (trouble.startsWith("알림")) all.get("알림").wait = 1500; if (trouble.startsWith("보상")) all.get("보상").down();
            var took = new ArrayList<Double>(); int failed = 0;
            for (int i = 0; i < N; i++) { long t = System.nanoTime(); try { way.giveBack(pg, "R" + i, all); } catch (Exception e) { failed++; } took.add((System.nanoTime() - t) / 1e6); }
            all.get("알림").wait = 20; if (trouble.startsWith("보상")) all.get("보상").up();                  // 고장이 나았어요
            await(20, "남은 일", () -> pg.number("SELECT count(*) FROM outbox WHERE sent_at IS NULL") == 0); crew.shutdownNow();
            var back = new HashSet<>(pg.rows("SELECT '/' || ride_id FROM ride WHERE state = 'RETURNED'")); var paid = all.get("보상").done;
            long unpaid = back.stream().filter(r -> !paid.contains(r)).count(), wrong = paid.stream().filter(r -> !back.contains(r)).count();
            Collections.sort(took); say("%s%s%s%s%s%s", wide(name, 24), wide(trouble, 14), wide("%,.0fms".formatted(took.get(N / 2)), 11), wide(failed + "건", 11), wide(unpaid + "건", 14), wrong + "건");
            for (var s : all.values()) s.server.stop(0);
        }
    }

    public static void main(String[] args) throws Exception {
        say("%s%s%s%s%s%s", wide("반납 " + N + "건", 24), wide("고장", 14), wide("손님 대기", 11), wide("반납 실패", 11), wide("못 받은 점수", 14), "헛 점수");
        for (String trouble : List.of("없음", "알림이 1.5초", "보상이 꺼짐")) {
            one("부르고, 안 되면 취소", WhoWaits::strict, trouble);
            one("부르고, 안 되면 넘어감", WhoWaits::loose, trouble);
            one("적어 두고 나중에", WhoWaits::later, trouble);
        }
    }
}
