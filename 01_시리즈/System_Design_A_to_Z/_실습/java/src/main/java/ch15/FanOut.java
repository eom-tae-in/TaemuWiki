package ch15;

import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static lab.Lab.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

/** 첫 화면은 대여소, 이용권, 날씨를 함께 보여 줘요. 차례로, 함께, 그리고 하나를 포기하며 불러 봐요. */
public class FanOut {
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    static volatile long weather = 120;
    static URI serve(java.util.function.LongSupplier ms) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", x -> { try (x) { Thread.sleep(ms.getAsLong()); x.sendResponseHeaders(204, -1); } catch (InterruptedException e) { throw new java.io.IOException(e); } });
        s.start(); return URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/");
    }
    static String get(URI u, String answer) throws Exception { http.send(HttpRequest.newBuilder(u).build(), HttpResponse.BodyHandlers.discarding()); return answer; }

    static URI station, pass, sky;
    static ExecutorService pool;
    static String inTurn() throws Exception { return get(station, "대여소") + " " + get(pass, "이용권") + " " + get(sky, "날씨"); }

    // #region three
    static String together() throws Exception {
        var a = pool.submit(() -> get(station, "대여소"));
        var b = pool.submit(() -> get(pass, "이용권"));
        var c = pool.submit(() -> get(sky, "날씨"));
        return a.get() + " " + b.get() + " " + c.get();           // 셋이 모두 올 때까지
    }
    static String whatWeHave() throws Exception {
        long until = System.nanoTime() + 200_000_000;            // 200ms까지만
        var a = pool.submit(() -> get(station, "대여소"));
        var b = pool.submit(() -> get(pass, "이용권"));
        var c = pool.submit(() -> get(sky, "날씨"));
        String must = a.get() + " " + b.get();                   // 꼭 있어야 하는 둘
        try {
            return must + " " + c.get(until - System.nanoTime(), NANOSECONDS);
        } catch (TimeoutException e) {
            c.cancel(true);                                      // 포기했다고 알려요
            return must + " (날씨 없음)";
        }
    }
    // #endregion

    interface Way { String go() throws Exception; }
    static void time(String title, Way way) throws Exception {
        long t = System.nanoTime(); var answer = way.go(); say("  %-10s %5dms   %s", title, (System.nanoTime() - t) / 1_000_000, answer);
    }
    public static void main(String[] x) throws Exception {
        station = serve(() -> 40); pass = serve(() -> 60); sky = serve(() -> weather);
        inTurn();                                                 // 첫 연결의 준비 시간은 빼요
        try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
            pool = workers;
            for (long slow : new long[]{120, 2000}) {
                weather = slow; say(slow == 120 ? "[평소] 대여소 40ms, 이용권 60ms, 날씨 120ms" : "[날씨가 느린 날] 날씨 2,000ms");
                time("차례로", FanOut::inTurn); time("함께", FanOut::together); time("있는 것만", FanOut::whatWeHave);
            }
        }
        System.exit(0);
    }
}
