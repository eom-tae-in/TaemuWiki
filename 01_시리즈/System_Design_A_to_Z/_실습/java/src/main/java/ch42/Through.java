package ch42;

import static lab.Lab.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** 이동통신으로 천천히 올라오는 사진을 우리 서버가 받을 때와, 저장소가 바로 받을 때 다른 요청이 얼마나 기다리는지 재요. */
public class Through {
    static final int SIZE = 3_000_000; static final int THREADS = 20;
    static HttpServer server(Executor pool) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 200); s.setExecutor(pool);
        s.createContext("/photo", x -> { x.getRequestBody().readAllBytes(); x.sendResponseHeaders(201, -1); x.close(); });
        s.createContext("/ticket", x -> { byte[] url = Store.uploadUrl("report/F1/" + UUID.randomUUID(), "image/jpeg", SIZE, Duration.ofMinutes(5)).url().toString().getBytes(); x.sendResponseHeaders(200, url.length); x.getResponseBody().write(url); x.close(); });
        s.createContext("/rental", x -> { try { Thread.sleep(5); } catch (InterruptedException e) {} x.sendResponseHeaders(200, -1); x.close(); });
        s.start(); return s;
    }
    static void slowUpload(int port) throws Exception {                       // 10Mbps쯤: 60ms마다 75KB
        try (var k = new Socket("127.0.0.1", port)) {
            var out = k.getOutputStream(); out.write(("POST /photo HTTP/1.1\r\nHost: x\r\nConnection: close\r\nContent-Length: " + SIZE + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII)); byte[] part = new byte[75_000];
            for (int i = 0; i < SIZE / part.length; i++) { out.write(part); out.flush(); Thread.sleep(60); } k.getInputStream().read();
        }
    }
    static double call(int port, String path) throws Exception {
        long t = System.nanoTime(); try (var k = new Socket("127.0.0.1", port)) { k.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: x\r\nConnection: close\r\n\r\n").getBytes()); k.getInputStream().readAllBytes(); } return (System.nanoTime() - t) / 1e6;
    }
    static void run(String name, boolean direct) throws Exception {
        try (var ours = Executors.newFixedThreadPool(THREADS); var theirs = Executors.newCachedThreadPool(); var many = Executors.newCachedThreadPool()) {      // JDK의 간이 서버는 읽는 동안 synchronized라 자바 21에서는 가상 스레드를 못 써요
            var app = server(ours); var store = server(theirs); int port = app.getAddress().getPort(); call(port, "/ticket"); call(port, "/rental");
            var took = Collections.synchronizedList(new ArrayList<Double>()); var ticket = Collections.synchronizedList(new ArrayList<Double>()); var jobs = new ArrayList<Future<?>>();
            for (int i = 0; i < 60; i++) jobs.add(many.submit(() -> { if (direct) ticket.add(call(port, "/ticket")); slowUpload((direct ? store : app).getAddress().getPort()); return null; }));
            Thread.sleep(300); long t0 = System.nanoTime();
            for (int i = 0; i < 200; i++) { Thread.sleep(Math.max(0, (t0 + i * 20_000_000L - System.nanoTime()) / 1_000_000)); jobs.add(many.submit(() -> { took.add(call(port, "/rental")); return null; })); }
            for (var j : jobs) j.get(); app.stop(0); store.stop(0);
            say("%s대여 p50 %,6.0fms, p99 %,6.0fms%s", pad(name, 26), percentile(took, 50), percentile(took, 99), direct ? "   주소 만들기 p50 %.0fms".formatted(percentile(ticket, 50)) : "");
        }
    }
    public static void main(String[] a) throws Exception {
        say("3MB 사진 60장이 10Mbps쯤으로 함께 올라와요. 우리 서버의 스레드는 %d개", THREADS);
        run("우리 서버를 거쳐서", false); run("저장소로 바로", true);
    }
}
