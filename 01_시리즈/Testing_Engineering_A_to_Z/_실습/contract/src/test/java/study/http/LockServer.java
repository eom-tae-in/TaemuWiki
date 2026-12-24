package study.http;

import com.sun.net.httpserver.*;

import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** 기억하는 자물쇠 모형. 받은 명령과 움직인 횟수를 세고, 정한 장면대로 답을 삼켜요. */
public class LockServer implements AutoCloseable {
    public enum Scene { ACK, LOST_KNOWN, LOST_UNKNOWN, NOT_DELIVERED }

    private final HttpServer server;
    private final Scene scene;
    private final CountDownLatch answer = new CountDownLatch(1);    // 열릴 때까지 답을 붙잡아요
    public final List<String> received = new CopyOnWriteArrayList<>();
    public final List<String> asked = new CopyOnWriteArrayList<>();
    public volatile int attempts;                                   // 앞의 중계기까지 온 횟수
    public volatile int effects;                                    // 문이 정말 움직인 횟수

    public LockServer(Scene scene) throws IOException {
        this.scene = scene;
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/commands", this::handle);
        server.start();
    }

    // #region handle
    private void handle(HttpExchange e) throws IOException {
        if (e.getRequestMethod().equals("GET")) { lookup(e); return; }

        synchronized (this) { attempts++; }
        if (scene == Scene.NOT_DELIVERED) { e.close(); return; }    // 장치에 닿기 전에 끊어요
        String id = new String(e.getRequestBody().readAllBytes())
                .replaceAll(".*\"commandId\":\"([^\"]+)\".*", "$1");
        synchronized (this) { received.add(id); effects++; }        // 문이 움직였어요
        if (scene != Scene.ACK) await(answer);                      // 그리고 답을 하지 않아요
        reply(e, 200, "{\"result\":\"OPENED\"}");
    }
    // #endregion

    private void lookup(HttpExchange e) throws IOException {
        String id = e.getRequestURI().getPath().replace("/commands/", "");
        asked.add(id);
        boolean found = (scene == Scene.LOST_KNOWN || scene == Scene.ACK) && received.contains(id);
        reply(e, found ? 200 : 404, found ? "{\"result\":\"OPENED\"}" : "{}");
    }
    private static void reply(HttpExchange e, int status, String body) throws IOException {
        byte[] bytes = body.getBytes();
        e.getResponseHeaders().add("Content-Type", "application/json");
        e.sendResponseHeaders(status, bytes.length);
        try (var out = e.getResponseBody()) { out.write(bytes); }
    }
    private static void await(CountDownLatch latch) {
        try { latch.await(10, TimeUnit.SECONDS); } catch (InterruptedException x) { Thread.currentThread().interrupt(); }
    }

    public URI uri() { return URI.create("http://localhost:" + server.getAddress().getPort()); }
    @Override public void close() { answer.countDown(); server.stop(0); }
}
