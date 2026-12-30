import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.concurrent.*;

/**
 * 자전거 대여 하나에 결제(100ms), 영수증(300ms), 통계(200ms)가 따라와요. 부르는 방법 셋을 견줘요.
 *   /rent?how=turn    차례로 부르고 기다려요
 *   /rent?how=together 한꺼번에 부르고 모두 기다려요
 *   /rent?how=later   결제만 기다리고, 나머지는 "대여됨"이라고 적어 두기만 해요
 *   /mail/off, /mail/on   영수증 서버를 끄고 켜요
 */
public class Rent {
    static final HttpClient http = HttpClient.newBuilder().executor(Executors.newVirtualThreadPerTaskExecutor()).build();
    static final BlockingQueue<String> rented = new LinkedBlockingQueue<>();      // 적어 두는 곳. 앱이 꺼지면 사라져요 (21-07에서 따로 떼요)
    static HttpServer mail;

    static CompletableFuture<Integer> call(int port) {
        return http.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/")).build(), HttpResponse.BodyHandlers.discarding()).thenApply(HttpResponse::statusCode);
    }

    static String rent(String how) throws Exception {
        switch (how) {
            case "turn" -> { call(9001).get(); call(9002).get(); call(9003).get(); }
            case "together" -> CompletableFuture.allOf(call(9001), call(9002), call(9003)).get();
            case "later" -> { call(9001).get(); rented.put("자전거 123 대여됨"); }
        }
        return "대여 완료";
    }

    static void listen() {                                  // "대여됨"을 듣고 영수증을 보내는 쪽. 실패하면 다시 해요
        while (true) try {
            String event = rented.take();
            for (int n = 1; ; n++) try { call(9002).get(); System.out.println("영수증 보냄, 시도 " + n + "번: " + event); break; }
            catch (ExecutionException e) { Thread.sleep(1000); }
        } catch (InterruptedException e) { return; }
    }

    static HttpServer serve(int port, HttpHandler h) throws Exception {
        var s = HttpServer.create(new InetSocketAddress(port), 100);
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", x -> { try (x) { h.handle(x); } }); s.start(); return s;
    }
    static HttpHandler work(int ms) { return x -> { rest(ms); x.sendResponseHeaders(204, -1); }; }
    static void rest(int ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }

    public static void main(String[] a) throws Exception {
        serve(9001, work(100)); mail = serve(9002, work(300)); serve(9003, work(200));
        Thread.ofVirtual().start(Rent::listen);
        serve(8080, x -> {
            String path = x.getRequestURI().getPath(), body; int code = 200;
            try {
                body = switch (path) {
                    case "/mail/off" -> { mail.stop(0); yield "영수증 서버 꺼짐"; }
                    case "/mail/on" -> { mail = serve(9002, work(300)); yield "영수증 서버 켜짐"; }
                    default -> rent(x.getRequestURI().getQuery().substring(4));
                };
            } catch (Exception e) { code = 500; body = "대여 실패: " + e.getCause().getClass().getSimpleName(); }
            byte[] b = body.getBytes("UTF-8"); x.sendResponseHeaders(code, b.length); x.getResponseBody().write(b);
        });
        System.out.println("켜짐");
    }
}
