package ch46;

import static lab.Lab.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 같은 서버를 세 방법으로 재요. 서버는 한 건에 5ms 걸리고, 4초째에 1초 동안 멈춰요. 목표는 초당 400건, 8초예요. */
public class Loads {
    static final int RATE = 400, SECONDS = 8;
    static volatile long begin; static URI place;
    record Shot(double fromPlan, double fromSend) {}                       // 보내려던 때부터, 실제로 보낸 때부터(ms)

    static void serve() throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 4096); s.setExecutor(Executors.newFixedThreadPool(600));
        var desks = new Semaphore(8, true);                               // 함께 여덟 건까지
        s.createContext("/", x -> { try (x) {
            double at = (System.nanoTime() - begin) / 1e9;
            if (at > 4 && at < 5) Thread.sleep((long) ((5 - at) * 1000)); // 모두가 1초를 멈춰요
            desks.acquire(); try { Thread.sleep(5); } finally { desks.release(); }
            x.sendResponseHeaders(204, -1);
        } catch (InterruptedException e) { throw new IllegalStateException(e); } });
        s.start(); place = URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/");
    }
    static void ask(HttpClient http) { try { http.send(HttpRequest.newBuilder(place).build(), HttpResponse.BodyHandlers.discarding()); } catch (Exception e) { throw new IllegalStateException(e); } }
    static void until(long nanos) throws InterruptedException { long left = nanos - System.nanoTime(); if (left > 0) TimeUnit.NANOSECONDS.sleep(left); }

    // #region closed
    /** 닫힌 부하: 여덟 사람이 답을 받고 15ms 쉰 뒤 다음을 눌러요. */
    static List<Shot> closed(HttpClient http, int people) throws Exception {
        return together(people, me -> {
            var mine = new ArrayList<Shot>();
            while (System.nanoTime() - begin < SECONDS * 1e9) {
                long sent = System.nanoTime(); ask(http);
                double ms = (System.nanoTime() - sent) / 1e6;
                mine.add(new Shot(ms, ms)); Thread.sleep(15);
            }
            return mine;
        });
    }
    // #endregion
    // #region open
    /** 열린 부하: 서버가 답하든 말든 정해진 시각마다 보내요. senders는 함께 보낼 수 있는 수예요. */
    static List<Shot> open(HttpClient http, int senders) throws Exception {
        var next = new AtomicInteger();
        return together(senders, me -> {
            var mine = new ArrayList<Shot>();
            for (int i; (i = next.getAndIncrement()) < RATE * SECONDS; ) {
                long plan = begin + i * 1_000_000_000L / RATE;       // i번째를 보낼 시각
                until(plan);
                long sent = System.nanoTime(); ask(http);
                long done = System.nanoTime();
                mine.add(new Shot((done - plan) / 1e6, (done - sent) / 1e6));
            }
            return mine;
        });
    }
    // #endregion
    interface Job { List<Shot> run(int me) throws Exception; }
    static List<Shot> together(int people, Job job) throws Exception {
        begin = System.nanoTime() + 200_000_000L;
        try (var all = Executors.newVirtualThreadPerTaskExecutor()) {
            var parts = new ArrayList<Future<List<Shot>>>();
            for (int i = 0; i < people; i++) { int me = i; parts.add(all.submit(() -> { until(begin); return job.run(me); })); }
            var out = new ArrayList<Shot>(); for (var p : parts) out.addAll(p.get()); return out;
        }
    }
    static void line(String name, List<Shot> shots, boolean fromPlan) {
        var ms = shots.stream().map(s -> fromPlan ? s.fromPlan() : s.fromSend()).toList();
        say("%s%,6d   %5.0f  %5.0f  %5.0f   %5d", pad(name, 38), shots.size(), percentile(ms, 50), percentile(ms, 99), percentile(ms, 100), ms.stream().filter(v -> v > 100).count());
    }
    public static void main(String[] a) throws Exception {
        serve(); var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
        begin = System.nanoTime() - 60_000_000_000L; for (int i = 0; i < 300; i++) ask(http);        // 데우기
        say("%s보낸 수   p50    p99    최대   100ms 넘은 것", pad("부하를 준 방법", 37));
        line("닫힌 부하, 여덟 사람", closed(http, 8), false);
        var few = open(http, 16);
        line("열린 부하, 연결 16개, 보낸 때부터", few, false);
        line("열린 부하, 연결 16개, 보내려던 때부터", few, true);
        line("열린 부하, 연결 넉넉히, 보내려던 때부터", open(http, 500), true);
        System.exit(0);
    }
}
