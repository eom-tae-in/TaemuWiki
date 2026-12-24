package study.unlock;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/** 로컬 포트에서 도는 장치 모형. strict면 약속한 필드 이름이 아닌 요청을 거절해요. */
public class DeviceServer implements AutoCloseable {
    private final HttpServer server;
    public final List<String> received = new ArrayList<>();

    public DeviceServer(boolean strict, String idField) {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) { throw new IllegalStateException(e); }
        server.createContext("/commands", exchange -> {
            String path = exchange.getRequestURI().getPath();
            if (exchange.getRequestMethod().equals("POST")) {
                String body = new String(exchange.getRequestBody().readAllBytes());
                String id = body.replaceAll(".*\"" + idField + "\":\"([^\"]+)\".*", "$1");
                boolean known = !id.equals(body);
                if (strict && !known) { answer(exchange, 400, "{\"error\":\"" + idField + " is required\"}"); return; }
                synchronized (received) { received.add(known ? id : "?"); }
                answer(exchange, 200, "{\"result\":\"OPENED\"}");
            } else {
                String id = path.substring(path.lastIndexOf('/') + 1);
                boolean found; synchronized (received) { found = received.contains(id); }
                answer(exchange, found ? 200 : 404, found ? "{\"result\":\"OPENED\"}" : "{}");
            }
        });
        server.start();
    }

    private static void answer(HttpExchange e, int status, String body) throws IOException {
        byte[] bytes = body.getBytes();
        e.getResponseHeaders().add("Content-Type", "application/json");
        e.sendResponseHeaders(status, bytes.length);
        try (var out = e.getResponseBody()) { out.write(bytes); }
    }

    public URI uri() { return URI.create("http://localhost:" + server.getAddress().getPort()); }
    @Override public void close() { server.stop(0); }
}
