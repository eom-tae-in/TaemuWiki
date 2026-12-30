import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.Executors;

/** 요청마다 새 클라이언트를 만들 때와 하나를 다시 쓸 때를 비교해요. 임시 포트가 10개인 컨테이너에서 실행하세요. */
public class HttpReuse {
    public static void main(String[] args) throws Exception {
        var newEach = server(8080);
        var shared = server(8081);
        report("요청마다 새 클라이언트", 8080, null);
        try (var client = HttpClient.newHttpClient()) { report("클라이언트 하나를 다시 씀", 8081, client); }
        newEach.stop(0);
        shared.stop(0);
    }

    static void report(String name, int port, HttpClient client) {
        var results = new TreeMap<String, Integer>();
        for (int i = 0; i < 50; i++) {
            String result;
            try { result = "성공"; if (client != null) call(client, port); else try (var once = HttpClient.newHttpClient()) { call(once, port); } }
            catch (Exception e) { result = e.getClass().getSimpleName() + ": " + e.getMessage(); }
            results.merge(result, 1, Integer::sum);
        }
        System.out.println(name + ", 요청 50번: " + results);
    }

    static void call(HttpClient client, int port) throws Exception {
        client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/")).build(), HttpResponse.BodyHandlers.ofString());
    }

    static HttpServer server(int port) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 100);
        s.createContext("/", x -> { try (x) { x.sendResponseHeaders(200, 2); x.getResponseBody().write("ok".getBytes()); } });
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.start();
        return s;
    }
}
