package ch46;

import static lab.Lab.*;
import java.net.URI;
import java.net.http.*;
import java.sql.Connection;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 통합 프로젝트에 대여 요청을 단계마다 두 배로 부어요. 요청마다 다른 자전거라서 거절은 없어야 해요.
 *  쓰는 법: Steps 앱주소 DB주소 단계의길이(초) 처음자전거 초당건수… */
public class Steps {
    static final int MAX_FLYING = 2000;                    // 이보다 많이 떠 있으면 보내지 못한 것으로 세요
    static HttpClient http; static String home; static int bike;

    // #region step
    record Result(int planned, int sent, int ok, int failed, List<Double> ms, double lateMs) {}
    static Result step(int perSecond, int seconds) throws Exception {
        int planned = perSecond * seconds, skipped = 0;
        var flying = new AtomicInteger(); var ok = new AtomicInteger(); var failed = new AtomicInteger();
        var ms = new ConcurrentLinkedQueue<Double>(); var late = new ArrayList<Double>();
        long begin = System.nanoTime();
        for (int i = 0; i < planned; i++) {
            long plan = begin + i * 1_000_000_000L / perSecond;
            long left = plan - System.nanoTime(); if (left > 0) TimeUnit.NANOSECONDS.sleep(left);
            late.add((System.nanoTime() - plan) / 1e6);    // 발생기가 제때 보냈나
            if (flying.get() >= MAX_FLYING) { skipped++; continue; }
            flying.incrementAndGet();
            http.sendAsync(ask(bike++), HttpResponse.BodyHandlers.discarding()).whenComplete((r, e) -> {
                flying.decrementAndGet();
                if (e == null && r.statusCode() == 202) { ok.incrementAndGet(); ms.add((System.nanoTime() - plan) / 1e6); }
                else failed.incrementAndGet();
            });
        }
        double took = (System.nanoTime() - begin) / 1e9;
        while (flying.get() > 0) Thread.sleep(5);
        return new Result(planned, planned - skipped, ok.get(), failed.get(), List.copyOf(ms), percentile(late, 99));
    }
    // #endregion
    static HttpRequest ask(int n) {
        return HttpRequest.newBuilder(URI.create(home + "/v1/ride-intents")).timeout(Duration.ofSeconds(5)).header("Authorization", "Bearer lab-a-u1")
            .header("Idempotency-Key", "E" + n).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{\"bike_id\":\"E" + n + "\"}")).build();
    }
    static double metric(String name) throws Exception {
        String page = http.send(HttpRequest.newBuilder(URI.create(home + "/actuator/prometheus")).build(), HttpResponse.BodyHandlers.ofString()).body();
        return page.lines().filter(l -> l.startsWith(name)).mapToDouble(l -> Double.parseDouble(l.substring(l.lastIndexOf(' ') + 1))).sum();
    }
    /** 단계가 도는 동안 0.1초마다 들여다본, 연결을 기다리는 스레드의 가장 큰 수 */
    static double watch(AtomicBoolean on) {
        try { double most = 0; while (on.get()) { most = Math.max(most, metric("hikaricp_connections_pending")); Thread.sleep(100); } return most; }
        catch (Exception e) { throw new CompletionException(e); }
    }

    public static void main(String[] a) throws Exception {
        home = a[0]; int seconds = Integer.parseInt(a[2]); bike = Integer.parseInt(a[3]);
        http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).executor(Executors.newFixedThreadPool(4)).build();
        try (Connection db = java.sql.DriverManager.getConnection(a[1])) {
            int cores = Runtime.getRuntime().availableProcessors();
            say("목표 보냄 성공 실패   p50  p99 늦게보냄  대기  CPU  밀린 명령 늦은 확인");
            for (int i = 4; i < a.length; i++) {
                int rate = Integer.parseInt(a[i]); long before = one(db, "SELECT coalesce(max(id), 0) FROM lock_commands");
                double cpu = metric("process_cpu_time_ns_total"); long from = System.nanoTime();
                var on = new AtomicBoolean(true); var eyes = CompletableFuture.supplyAsync(() -> watch(on));
                var r = step(rate, seconds); on.set(false); double used = (metric("process_cpu_time_ns_total") - cpu) / (System.nanoTime() - from) / cores;
                long left = one(db, "SELECT count(*) FROM lock_commands WHERE status = 'PENDING'");
                for (long w = left; w > 0; w = one(db, "SELECT count(*) FROM lock_commands WHERE confirmed_at IS NULL")) Thread.sleep(200);   // 다음 단계 전에 비워요
                double lateConfirm = ((Number) one(db, "SELECT 100.0 * count(*) FILTER (WHERE confirmed_at - created_at > interval '1 second') / count(*) FROM lock_commands WHERE id > ?", before)).doubleValue();
                say("%4d %4d %4d %4d  %4.0f %4.0f  %4.0fms  %4.0f %3.0f%%  %,8d %7.0f%%", rate, r.sent() / seconds, r.ok() / seconds, r.planned() - r.ok(),
                    percentile(r.ms(), 50), percentile(r.ms(), 99), r.lateMs(), eyes.get(), used * 100, left, lateConfirm);
            }
        }
        System.exit(0);
    }
}
