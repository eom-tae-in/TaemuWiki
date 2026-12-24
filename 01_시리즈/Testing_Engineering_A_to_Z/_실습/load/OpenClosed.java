import com.sun.net.httpserver.HttpServer;

import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

/** 10초 가운데 1.5초 동안 멈추는 서버를 두 방법으로 재요. 멈춤은 같은데 숫자가 달라요. */
public class OpenClosed {
    static final long SECONDS = 10, STOP_AT = 4_000, STOP_FOR = 1_500;
    static volatile long began;
    static final HttpClient http = HttpClient.newBuilder().executor(Executors.newVirtualThreadPerTaskExecutor()).build();
    static URI uri;

    public static void main(String[] args) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("localhost", 0), 1_000);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", q -> {
            long at = now();
            sleep(at >= STOP_AT && at < STOP_AT + STOP_FOR ? STOP_AT + STOP_FOR - at + 5 : 5);
            q.sendResponseHeaders(204, -1); q.close();
        });
        server.start(); uri = URI.create("http://localhost:" + server.getAddress().getPort() + "/");
        began = System.nanoTime(); for (int i = 0; i < 300; i++) send();              // 먼저 데워요
        print("답을 받고 다음을 보내기", closed());
        print("정한 시각마다 보내기", open());
        server.stop(0); System.exit(0);
    }

    // #region closed
    /** 손님 한 명이 답을 받은 뒤 5ms 쉬고 다시 보내요. */
    static List<Long> closed() throws Exception {
        var took = new ArrayList<Long>();
        began = System.nanoTime();
        while (now() < SECONDS * 1_000) {
            long sent = now(); send(); took.add(now() - sent);
            sleep(5);
        }
        return took;
    }
    // #endregion

    // #region open
    /** 10ms마다 새 손님이 와요. 앞 손님의 답을 기다리지 않아요. */
    static List<Long> open() throws Exception {
        var took = Collections.synchronizedList(new ArrayList<Long>());
        began = System.nanoTime();
        try (var customers = Executors.newVirtualThreadPerTaskExecutor()) {
            for (long due = 0; due < SECONDS * 1_000; due += 10) {
                sleep(due - now());
                long planned = due;                     // 보내려던 시각부터 재요
                customers.submit(() -> {
                    send(); return took.add(now() - planned);
                });
            }
        }
        return took;
    }
    // #endregion

    static void print(String name, List<Long> took) {
        var t = took.stream().sorted().toList();
        System.out.printf("%s: 요청 %,d개, 1초 넘게 기다린 요청 %d개%n  p50 %,dms, p95 %,dms, p99 %,dms, 가장 느림 %,dms%n", name, t.size(),
                t.stream().filter(ms -> ms > 1_000).count(), at(t, .50), at(t, .95), at(t, .99), t.getLast());
    }
    static long at(List<Long> sorted, double p) { return sorted.get((int) Math.ceil(p * sorted.size()) - 1); }
    static long now() { return (System.nanoTime() - began) / 1_000_000; }
    static void send() throws Exception { http.send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.discarding()); }
    static void sleep(long ms) { if (ms > 0) try { Thread.sleep(ms); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
}
