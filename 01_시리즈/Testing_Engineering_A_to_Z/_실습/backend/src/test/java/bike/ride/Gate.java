package bike.ride;

import com.sun.net.httpserver.*;

import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** 자물쇠 장치의 모형. 진짜 HTTP로 답하고, 문이 움직인 횟수를 세요. */
class Gate {
    private final HttpServer server;
    private final Map<String, String> openedAt = new ConcurrentHashMap<>();
    private volatile boolean loseAnswers;
    private volatile int sent, asked, moved;

    Gate() {
        try { server = HttpServer.create(new InetSocketAddress("localhost", 0), 50); } catch (IOException e) { throw new IllegalStateException(e); }
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/commands", this::handle);
        server.start();
    }
    void restart(boolean loseAnswers) { this.loseAnswers = loseAnswers; sent = asked = moved = 0; openedAt.clear(); }
    String url() { return "http://localhost:" + server.getAddress().getPort(); }
    String told() { return "보냄 " + sent + ", 물음 " + asked + ", 움직임 " + moved; }

    // #region handle
    private synchronized void handle(HttpExchange e) throws IOException {
        if (e.getRequestMethod().equals("GET")) {
            asked++;
            String id = e.getRequestURI().getPath().replace("/commands/", "");
            answer(e, openedAt.get(id));
            return;
        }
        sent++; moved++;                                // 문이 움직였어요
        String id = text(e).replaceAll(".*\"commandId\":\"(\\w+)\".*", "$1");
        openedAt.put(id, "2026-05-18T09:00:37+09:00");
        if (loseAnswers) e.close();                     // 그리고 답 없이 끊어요
        else answer(e, openedAt.get(id));
    }
    // #endregion
    private static String text(HttpExchange e) throws IOException { return new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8); }
    private static void answer(HttpExchange e, String at) throws IOException {
        byte[] body = (at == null ? "{}" : "{\"result\":\"OPENED\",\"openedAt\":\"" + at + "\"}").getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().add("Content-Type", "application/json");
        e.sendResponseHeaders(at == null ? 404 : 200, body.length);
        try (var out = e.getResponseBody()) { out.write(body); }
    }
}
