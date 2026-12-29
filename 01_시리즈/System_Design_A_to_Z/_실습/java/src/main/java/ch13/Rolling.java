package ch13;

import static lab.Lab.*;

import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** 서버를 내리는 동안 초당 100건씩 서로 다른 자전거를 확보해 봐요. 앱이 들은 답과 DB에 남은 것을 견줘요. */
public class Rolling {
    public static void main(String[] a) throws Exception {
        String url = a[0], from = a[1]; int seconds = Integer.parseInt(a[2]);
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
        var heard = new ConcurrentHashMap<String, Integer>(); long start = System.nanoTime();
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 100 * seconds; i++) {
                long due = start + i * 10_000_000L; while (System.nanoTime() < due) Thread.sleep(1);
                var bike = from + i;
                threads.submit(() -> {
                    var q = HttpRequest.newBuilder(URI.create(url + "/v1/ride-intents")).timeout(Duration.ofSeconds(5)).header("Authorization", "Bearer lab-a-u1")
                        .header("Idempotency-Key", bike).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{\"bike_id\":\"" + bike + "\"}")).build();
                    try { heard.put(bike, http.send(q, HttpResponse.BodyHandlers.discarding()).statusCode()); } catch (Exception e) { heard.put(bike, 0); }
                });
            }
        }
        var codes = new TreeMap<Integer, Integer>(); heard.values().forEach(c -> codes.merge(c, 1, Integer::sum));
        int bad = heard.size() - codes.getOrDefault(202, 0), kept = 0;
        try (var c = java.sql.DriverManager.getConnection(a[3])) { for (var e : heard.entrySet()) if (e.getValue() != 202 && one(c, "SELECT 1 FROM rides WHERE bike_id = ?", e.getKey()) != null) kept++; }
        say("  성공 202  %3d건   받을 서버 없음 503  %2d건   답이 끊김  %d건", codes.getOrDefault(202, 0), codes.getOrDefault(503, 0), bad - codes.getOrDefault(503, 0));
        if (bad > 0) say("  실패로 들은 %d건 가운데 DB에 저장된 것 %d건", bad, kept);
        System.exit(0);
    }
}
