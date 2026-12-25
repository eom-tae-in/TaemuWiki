package ch47;

import static kit.Kit.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

/** 보상이 2초씩 걸릴 때, 보상과 상관없는 대여소 목록이 어떻게 되는지 봐요. 대여의 일꾼은 스무 명이에요. */
public class Cascade {
    static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).executor(Executors.newVirtualThreadPerTaskExecutor()).build();
    static final AtomicInteger hits = new AtomicInteger(); static int sickPort; static Semaphore seats; static Breaker breaker;

    static String points(int limitMs) throws Exception { return HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + sickPort + "/")).timeout(Duration.ofMillis(limitMs)).build(), BodyHandlers.ofString()).body(); }

    //#region guards
    /** 1. 아무것도 안 함 */
    static String bare() throws Exception { return points(60_000); }
    /** 2. 시간 제한. 넘으면 빈칸 */
    static String timed() {
        try { return points(300); } catch (Exception e) { return "빈칸"; }
    }
    /** 3. 격벽. 보상을 기다리는 일꾼은 다섯 명까지 */
    static String walled() {
        if (!seats.tryAcquire()) return "빈칸";
        try { return timed(); } finally { seats.release(); }
    }
    /** 4. 격벽 안에 회로 차단기 */
    static String broken() {
        if (!seats.tryAcquire()) return "빈칸";
        try { return breaker.call(() -> points(300), "빈칸"); }
        finally { seats.release(); }
    }
    //#endregion
    interface Guard { String get() throws Exception; }

    static HttpServer server(java.util.concurrent.Executor workers) throws Exception { var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 500); s.setExecutor(workers); s.start(); return s; }
    static void answer(com.sun.net.httpserver.HttpExchange x, String body) { try { byte[] b = body.getBytes("UTF-8"); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close(); } catch (java.io.IOException gone) { x.close(); } }

    static final int[] W = {28, 16, 18};
    static void run(String name, Guard guard) throws Exception {
        hits.set(0); seats = new Semaphore(5); breaker = new Breaker(5, 2000);
        var workers = Executors.newFixedThreadPool(20); var app = server(workers); int port = app.getAddress().getPort();
        app.createContext("/stations", x -> answer(x, "대여소 3곳"));
        app.createContext("/me", x -> { try { answer(x, guard.get()); } catch (Exception e) { x.close(); } });
        var ok = new java.util.concurrent.ConcurrentHashMap<String, AtomicInteger>(); var all = new java.util.ArrayList<CompletableFuture<?>>();
        for (int i = 0; i < 300; i++) {                      // 3초 동안 1초에 100명씩 두 화면을 열어요
            for (String path : new String[]{"/stations", "/me"}) all.add(HTTP.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(1)).build(), BodyHandlers.ofString()).handle((a, e) -> e == null && a.statusCode() == 200 ? ok.computeIfAbsent(path, k -> new AtomicInteger()).incrementAndGet() : 0));
            nap(10);
        }
        CompletableFuture.allOf(all.toArray(CompletableFuture[]::new)).join(); app.stop(0); workers.shutdownNow();
        row(W, name, percent(ok.get("/stations")), percent(ok.get("/me")), hits.get() + "번");
    }
    static String percent(AtomicInteger n) { return (n == null ? 0 : n.get()) * 100 / 300 + "%"; }

    public static void main(String[] args) throws Exception {
        var sick = server(Executors.newVirtualThreadPerTaskExecutor()); sickPort = sick.getAddress().getPort(); sick.createContext("/", x -> { hits.incrementAndGet(); nap(2000); answer(x, "200점"); });
        var warm = server(Runnable::run); warm.createContext("/", x -> answer(x, "ok")); for (int i = 0; i < 50; i++) HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + warm.getAddress().getPort() + "/")).build(), BodyHandlers.ofString()); warm.stop(0);
        row(W, "대여가 한 일", "대여소 목록", "내 정보", "아픈 보상에 간 부름");
        run("아무것도 안 함", Cascade::bare); run("시간 제한 300ms", Cascade::timed); run("거기에 격벽 다섯 자리", Cascade::walled); run("거기에 회로 차단기", Cascade::broken);
        say("\n1초 안에 화면이 뜬 비율이에요. 내 정보는 포인트 칸이 비어도 뜬 것으로 셌어요."); System.exit(0);
    }
}
