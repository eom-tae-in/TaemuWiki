package ch53;

import static kit.Kit.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.sql.Connection;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;

/** 앞문이 주소마다 옛 앱과 새 앱으로 나눠 보내요. 앱 둘과 앞문이 모두 진짜 HTTP로 이야기해요. */
public class Route {
    static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    static final Connection OLD = h2("old53"), NEW = h2("new53");
    static HttpServer app(java.util.function.Function<String, String> work) throws Exception { var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.createContext("/", x -> { byte[] b; try { b = work.apply(x.getRequestURI().getPath()).getBytes("UTF-8"); } catch (RuntimeException e) { b = ("오류 " + reason(e)).getBytes("UTF-8"); } x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close(); }); s.start(); return s; }
    static String call(int port, String path) { try { return HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build(), BodyHandlers.ofString()).body(); } catch (Exception e) { throw new IllegalStateException(e); } }
    static boolean tellOld; static int oldPort;
    static String points(Connection db) { return one(db, "SELECT coalesce(sum(p), 0) FROM point") + "점"; }
    static void finish(Connection db, int p) { write(db, "UPDATE rental SET back = true"); write(db, "INSERT INTO point VALUES(?)", p); }

    static String oldApp(String path) { return switch (path) { case "/returns" -> { finish(OLD, 200); yield "반납됨"; } case "/rentals" -> one(OLD, "SELECT back FROM rental").equals("TRUE") ? "반납함" : "타는 중"; default -> points(OLD); }; }
    static String newApp(String path) { return switch (path) { case "/returns" -> { if (tellOld) yield call(oldPort, "/returns"); finish(NEW, 200); yield "반납됨"; } case "/rentals" -> one(NEW, "SELECT back FROM rental").equals("TRUE") ? "반납함" : "타는 중"; default -> points(tellOld ? OLD : NEW); }; }

    static void day(String name, Map<String, Integer> routes, int elsewhere) throws Exception {
        for (var db : new Connection[]{OLD, NEW}) sql(db, "DELETE FROM point", "UPDATE rental SET back = false");
        var calls = new AtomicInteger();
        //#region front
        var front = app(path -> {
            calls.incrementAndGet();
            int port = routes.getOrDefault(path, elsewhere);  // 적힌 주소만 새 앱으로
            return call(port, path);
        });
        //#endregion
        int p = front.getAddress().getPort(); call(p, "/returns"); row(new int[]{42, 14, 14}, name, call(p, "/rentals"), call(p, "/points")); front.stop(0);
    }
    public static void main(String[] args) throws Exception {
        for (var db : new Connection[]{OLD, NEW}) sql(db, "CREATE TABLE rental(back boolean)", "INSERT INTO rental VALUES(false)", "CREATE TABLE point(p int)");
        var old = app(Route::oldApp); var neu = app(Route::newApp); oldPort = old.getAddress().getPort(); int n = neu.getAddress().getPort();
        row(new int[]{42, 14, 14}, "반납한 뒤에 본 화면", "내 대여", "내 포인트"); day("모두 옛 앱", Map.of(), oldPort); day("반납만 새 앱으로(새 DB에 씀)", Map.of("/returns", n), oldPort);
        tellOld = true; day("반납만 새 앱으로(옛 앱에 부탁함)", Map.of("/returns", n), oldPort); tellOld = false; day("반납, 내 대여, 포인트를 함께 새 앱으로", new TreeMap<>(Map.of("/returns", n, "/rentals", n, "/points", n)), oldPort); System.exit(0);
    }
}
