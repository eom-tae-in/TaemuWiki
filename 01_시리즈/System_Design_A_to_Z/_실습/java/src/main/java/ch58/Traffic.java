package ch58;

import static java.net.http.HttpResponse.BodyHandlers.ofString;
import static lab.Lab.*;
import java.net.URI;
import java.net.http.*;
import java.sql.Connection;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 훈련 동안 두 지역의 손님이에요. 다섯에 한 번은 답을 못 받고 같은 키로 다시 물어요.
 *  쓰는 법: Traffic 앱주소 장치주소 DB주소 */
public class Traffic {
    static HttpClient http; static String home, lock; static final Map<String, AtomicInteger> bike = Map.of("A", new AtomicInteger(), "B", new AtomicInteger());
    static final AtomicInteger flying = new AtomicInteger(), again = new AtomicInteger();
    static final Map<String, Queue<Double>> ms = Map.of("A", new ConcurrentLinkedQueue<>(), "B", new ConcurrentLinkedQueue<>());

    // #region press
    /** 한 번 누르기. 답을 못 받으면 같은 키로 다시 물어요. */
    static void press(String region) {
        String b = "D" + bike.get(region).getAndIncrement();
        long from = System.nanoTime();
        flying.incrementAndGet();
        boolean lost = ThreadLocalRandom.current().nextInt(5) == 0;
        var first = http.sendAsync(ask(region, b), ofString());
        var answer = !lost ? first : first.thenCompose(r -> {  // 앱은 못 받은 셈 쳐요
            again.incrementAndGet();
            return http.sendAsync(ask(region, b), ofString());
        });
        answer.whenComplete((r, e) -> {
            flying.decrementAndGet();
            if (e != null || r.statusCode() != 202) return;
            ms.get(region).add((System.nanoTime() - from) / 1e6);
        });
    }
    // #endregion
    static HttpRequest ask(String region, String b) {
        return HttpRequest.newBuilder(URI.create(home + "/v1/ride-intents")).timeout(Duration.ofSeconds(5)).header("Authorization", "Bearer lab-" + region.toLowerCase() + "-u1")
            .header("Idempotency-Key", b).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{\"bike_id\":\"" + b + "\"}")).build();
    }
    static void mode(String set) throws Exception { http.send(HttpRequest.newBuilder(URI.create(lock + "/mode")).POST(HttpRequest.BodyPublishers.ofString(set)).build(), HttpResponse.BodyHandlers.discarding()); }

    static void phase(Connection db, String name, int a, int b, int seconds) throws Exception {
        long before = ((Number) one(db, "SELECT coalesce(max(id), 0) FROM rides")).longValue(); ms.values().forEach(Queue::clear);
        long begin = System.nanoTime(); int total = (a + b) * seconds;
        for (int i = 0; i < total; i++) {
            long left = begin + i * 1_000_000_000L / (a + b) - System.nanoTime(); if (left > 0) TimeUnit.NANOSECONDS.sleep(left);
            press(i % (a + b) < b ? "B" : "A");
        }
        while (flying.get() > 0) Thread.sleep(5);
        mode("hang=");                                              // 장치의 통신은 여기서 돌아와요
        for (int i = 0; i < 150 && ((Number) one(db, "SELECT count(*) FROM lock_commands WHERE status <> 'CONFIRMED'")).intValue() > 0; i++) Thread.sleep(200);
        for (String region : List.of("A", "B")) {
            // #region wait
            var opened = one(db, """
                SELECT to_char(percentile_cont(0.95) WITHIN GROUP (ORDER BY extract(epoch FROM
                         coalesce(confirmed_at, now()) - r.created_at)), 'FM990.0')
                  FROM rides r JOIN lock_commands c ON c.ride_id = r.id
                 WHERE r.tenant_id = ? AND r.id > ?""", region, before);
            var late = one(db, """
                SELECT count(*) FILTER (WHERE confirmed_at - r.created_at > interval '3 seconds') || '/' || count(*)
                  FROM rides r JOIN lock_commands c ON c.ride_id = r.id
                 WHERE r.tenant_id = ? AND r.id > ?""", region, before);
            // #endregion
            say("  %s%s%s%s%s", pad(region.equals("A") ? name : "", 24), pad(region + " " + (region.equals("A") ? a : b) + "건/s", 13), pad("%.0fms".formatted(percentile(List.copyOf(ms.get(region)), 95)), 10), pad(opened + "초", 13), late + "건");
        }
    }

    public static void main(String[] a) throws Exception {
        home = a[0]; lock = a[1]; http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
        try (Connection db = java.sql.DriverManager.getConnection(a[2])) {
            for (int i = 0; i < 60; i++) { press("A"); press("B"); Thread.sleep(50); }          // 몸풀기
            while (flying.get() > 0) Thread.sleep(5);
            Thread.sleep(2500);
            say("  %s%s%s%s%s", pad("한 일", 24), pad("지역", 13), pad("응답 p95", 10), pad("열림 p95", 13), "3초 넘게 기다린 대여");
            phase(db, "평소", 12, 3, 6);
            phase(db, "A의 대여가 10배", 120, 3, 8);
            mode("hang=A"); phase(db, "A의 장치가 답하지 않음", 12, 3, 8);
            say("  답을 못 받고 다시 물은 요청 %d번. 누른 수 %d, 대여 %s건", again.get(), bike.values().stream().mapToInt(AtomicInteger::get).sum(), one(db, "SELECT count(*) FROM rides"));
        }
        System.exit(0);
    }
}
