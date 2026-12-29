package ch11;

import static lab.Lab.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.concurrent.*;

/** 대여 한 번이 장치, 요금, 알림을 부를 때. 줄줄이 기다리는 것과 적어 두고 답하는 것을 견줘요. */
public class Chain {
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    static HttpServer serve(String name, long ms, boolean broken) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", x -> { try (x) { Thread.sleep(ms); x.sendResponseHeaders(broken ? 503 : 200, -1); } catch (InterruptedException e) { throw new java.io.IOException(e); } });
        s.start(); return s;
    }
    static boolean call(HttpServer s) {
        try {
            var q = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/")).timeout(Duration.ofSeconds(1)).build();
            return http.send(q, HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
        } catch (Exception e) { return false; }
    }
    static void save() throws Exception { try (var c = open()) { write(c, "INSERT INTO todo(what) VALUES ('해제'), ('요금'), ('알림')"); } }

    // #region two
    static boolean waitAll(HttpServer lock, HttpServer fee, HttpServer push)
            throws Exception {
        save();
        return call(lock) && call(fee) && call(push);      // 셋이 다 끝나야 앱에 답해요
    }
    static boolean writeDown() throws Exception {
        save();                                            // 할 일 셋을 DB에 적었으면 앱에 답해요
        return true;
    }
    // #endregion

    static void run(String title, long lockMs, boolean pushBroken) throws Exception {
        var lock = serve("장치", lockMs, false); var fee = serve("요금", 40, false); var push = serve("알림", 60, pushBroken);
        call(lock); call(fee); call(push); save();          // 첫 연결의 준비 시간은 빼요
        long t = System.nanoTime(); boolean a = waitAll(lock, fee, push); long ms1 = (System.nanoTime() - t) / 1_000_000;
        t = System.nanoTime(); boolean b = writeDown(); long ms2 = (System.nanoTime() - t) / 1_000_000;
        say("[%s]", title);
        say("  다 기다리기      %-6s %5dms", a ? "성공" : "실패", ms1);
        say("  적어 두고 답하기  %-6s %5dms", b ? "접수" : "실패", ms2);
        lock.stop(0); fee.stop(0); push.stop(0);
    }
    public static void main(String[] x) throws Exception {
        try (var c = open()) { script(c, "DROP TABLE IF EXISTS todo; CREATE TABLE todo(id bigserial, what text)"); }
        run("모두 정상", 200, false); run("장치가 느린 날", 900, false); run("알림만 고장", 200, true);
        System.exit(0);
    }
}
