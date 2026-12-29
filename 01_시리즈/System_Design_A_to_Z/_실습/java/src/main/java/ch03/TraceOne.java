package ch03;

import static lab.Lab.*;

import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

/** 요청 한 건이 실제로 지나간 길을 적어요. 같은 구조에서 장치가 빠를 때와 느릴 때의 순서를 견줘요. */
public class TraceOne {
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    static final Queue<String> trace = new ConcurrentLinkedQueue<>();
    static void step(String from, String to, String what) { trace.add(from + " → " + to + " : " + what); }

    static URI url(HttpServer s, String path) { return URI.create("http://127.0.0.1:" + s.getAddress().getPort() + path); }
    static int post(URI to) throws Exception {
        return http.send(HttpRequest.newBuilder(to).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }
    static HttpServer serve(String path, Runnable work, int code) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.setExecutor(Executors.newCachedThreadPool());
        s.createContext(path, x -> { try (x) { work.run(); x.sendResponseHeaders(code, -1); } });
        s.start();
        return s;
    }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new RuntimeException(e); } }
    static void sql(String q) { try (var c = open()) { script(c, q); } catch (Exception e) { throw new RuntimeException(e); } }

    static void run(String title, long answerDelay, long lockDelay) throws Exception {
        trace.clear();
        sql("DROP TABLE IF EXISTS ride, command; CREATE TABLE ride(id text, state text); CREATE TABLE command(id text, sent boolean)");
        var done = new CountDownLatch(1);
        // 장치가 확인을 보내오는 주소와, 앱이 부르는 주소
        var confirm = serve("/confirm", () -> { step("대여 서비스", "원본 DB", "R1을 ACTIVE로"); sql("UPDATE ride SET state = 'ACTIVE'"); done.countDown(); }, 204);
        var api = serve("/rent", () -> {
            step("대여 서비스", "원본 DB", "R1 HELD와 명령 C1을 함께 저장");
            sql("INSERT INTO ride VALUES ('R1','HELD'); INSERT INTO command VALUES ('C1', false)");
            sleep(answerDelay); step("대여 서비스", "앱", "202 R1");
        }, 202);
        var lock = serve("/unlock", () -> Thread.startVirtualThread(() -> {
            sleep(lockDelay); step("모의 장치", "대여 서비스", "C1 동작 확인");
            try { post(url(confirm, "/confirm")); } catch (Exception e) { throw new RuntimeException(e); }
        }), 202);
        var worker = Thread.startVirtualThread(() -> {
            try (var c = open()) {
                while (one(c, "SELECT id FROM command WHERE NOT sent") == null) Thread.sleep(5);
                step("발송 작업", "원본 DB", "안 보낸 C1을 찾음");
                step("발송 작업", "모의 장치", "C1 해제 요청"); post(url(lock, "/unlock"));
                write(c, "UPDATE command SET sent = true");
            } catch (Exception e) { throw new RuntimeException(e); }
        });
        step("앱", "대여 서비스", "B17 확보 요청 K1"); post(url(api, "/rent"));
        done.await(10, TimeUnit.SECONDS); worker.join();
        say("[%s]", title);
        int n = 1; for (String s : trace) say("  %d  %s", n++, s);
        for (var s : List.of(confirm, api, lock)) s.stop(0);
    }
    public static void main(String[] args) throws Exception {
        run("장치가 느릴 때", 0, 200);
        run("응답이 느릴 때", 300, 0);
        System.exit(0);
    }
}
