package ch56;

import static lab.Lab.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 첫날의 부하(지도 300/s, 대여 3/s)를 1배, 3배, 10배로 부어요. 요청은 응답을 기다리지 않고 정한 때에 보내요.
 *  쓰는 법: FirstDay 앱주소 단계의길이(초) 처음자전거 배수… */
public class FirstDay {
    static final int MAPS = 300, RIDES = 3, MAX_FLYING = 2000;
    static HttpClient http; static String home; static final AtomicInteger bike = new AtomicInteger(); static final AtomicInteger flying = new AtomicInteger();

    // #region load
    static class Seen {
        final Queue<Double> ms = new ConcurrentLinkedQueue<>(); final AtomicInteger failed = new AtomicInteger();
        String line() { return pad(ms.isEmpty() ? "-" : "%,.0fms".formatted(percentile(List.copyOf(ms), 95)), 9) + pad(failed + "건", 9); }
    }
    static Seen[] step(int times, int seconds) throws Exception {
        var map = new Seen(); var ride = new Seen(); int perSecond = (MAPS + RIDES) * times;
        long begin = System.nanoTime();
        for (int i = 0; i < perSecond * seconds; i++) {
            long plan = begin + i * 1_000_000_000L / perSecond;
            long left = plan - System.nanoTime(); if (left > 0) TimeUnit.NANOSECONDS.sleep(left);
            boolean rent = i % (MAPS / RIDES + 1) == 0;           // 101번에 한 번은 대여
            send(rent ? rentOne() : lookAround(), plan, rent ? ride : map, rent ? 202 : 200);
        }
        while (flying.get() > 0) Thread.sleep(5);
        return new Seen[]{map, ride};
    }
    // #endregion
    static void send(HttpRequest q, long plan, Seen seen, int want) {
        if (flying.get() >= MAX_FLYING) { seen.failed.incrementAndGet(); return; }   // 더 띄우지 못한 것도 실패로 세요
        flying.incrementAndGet();
        http.sendAsync(q, HttpResponse.BodyHandlers.discarding()).whenComplete((r, e) -> {
            flying.decrementAndGet();
            if (e == null && r.statusCode() == want) seen.ms.add((System.nanoTime() - plan) / 1e6); else seen.failed.incrementAndGet();
        });
    }
    static HttpRequest lookAround() {      // 지역 안의 아무 곳에서 500m
        var r = ThreadLocalRandom.current();
        return ask("/v1/stations/nearby?lon=%.4f&lat=%.4f".formatted(127.0 + r.nextDouble() * 0.1, 37.5 + r.nextDouble() * 0.1)).build();
    }
    static HttpRequest rentOne() {
        int n = bike.getAndIncrement();
        return ask("/v1/ride-intents").header("Idempotency-Key", "F" + n).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{\"bike_id\":\"F" + n + "\"}")).build();
    }
    static HttpRequest.Builder ask(String path) { return HttpRequest.newBuilder(URI.create(home + path)).timeout(Duration.ofSeconds(3)).header("Authorization", "Bearer lab-a-u1"); }

    public static void main(String[] a) throws Exception {
        home = a[0]; int seconds = Integer.parseInt(a[1]); bike.set(Integer.parseInt(a[2]));
        http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).executor(Executors.newFixedThreadPool(3)).build();
        step(1, 4); step(2, 4);                                  // 몸풀기. 세지 않아요
        say("  %s%s%s%s%s%s", pad("배수", 7), pad("지도와 대여", 20), pad("지도 p95", 11), pad("지도 실패", 11), pad("대여 p95", 11), "대여 실패");
        for (int i = 3; i < a.length; i++) {
            int times = Integer.parseInt(a[i]); var s = step(times, seconds);
            say("  %s%s%s%s", pad(times + "배", 7), pad("%,d/s + %d/s".formatted(MAPS * times, RIDES * times), 20), pad(s[0].line(), 22), s[1].line().stripTrailing());
            Thread.sleep(1500);
        }
        System.exit(0);
    }
}
