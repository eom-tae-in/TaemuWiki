package ch49;

import static lab.Lab.*;

import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

/** 갓 켠 서버의 첫 손님들. 초당 60건씩 3초 보내고 1초마다 나눠 봐요. 요청마다 다른 자전거예요. */
public class First {
    record Shot(int second, double ms, int status) {}
    public static void main(String[] a) throws Exception {
        int rate = 60, seconds = 3, from = Integer.parseInt(a[1]);
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build(); var shots = new ConcurrentLinkedQueue<Shot>();
        http.send(HttpRequest.newBuilder(URI.create(a[0] + "/actuator/health/liveness")).build(), HttpResponse.BodyHandlers.discarding());     // 보내는 쪽의 준비는 빼요
        long start = System.nanoTime() + 100_000_000L;
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < rate * seconds; i++) {
                int n = i; long due = start + i * 1_000_000_000L / rate; while (System.nanoTime() < due) Thread.sleep(0, 200_000);
                threads.submit(() -> {
                    var q = HttpRequest.newBuilder(URI.create(a[0] + "/v1/ride-intents")).header("Authorization", "Bearer lab-a-u1").header("Idempotency-Key", "F" + from + "-" + n)
                        .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{\"bike_id\":\"S" + (from + n + 1) + "\"}")).build();
                    int code = http.send(q, HttpResponse.BodyHandlers.discarding()).statusCode();
                    return shots.add(new Shot(n / rate, (System.nanoTime() - due) / 1e6, code));
                });
            }
        }
        check(shots.stream().allMatch(s -> s.status == 202), "모두 202여야 해요");
        for (int s = 0; s < seconds; s++) { int at = s;
            var v = shots.stream().filter(x -> x.second == at).map(Shot::ms).toList();
            say("    %d초째  p50 %3.0fms  p99 %3.0fms", s + 1, percentile(v, 50), percentile(v, 99)); }
        System.exit(0);
    }
}
