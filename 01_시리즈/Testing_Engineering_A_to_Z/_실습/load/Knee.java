import com.sun.net.httpserver.HttpServer;

import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

/** 창구 네 개가 하나에 20ms씩 걸려요. 1초에 200개가 끝이에요. 들어오는 수를 늘려 가며 재요. */
public class Knee {
    static final HttpClient http = HttpClient.newBuilder().executor(Executors.newVirtualThreadPerTaskExecutor()).build();
    static URI uri;

    public static void main(String[] args) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("localhost", 0), 5_000);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.createContext("/", q -> { sleep(20_000_000); q.sendResponseHeaders(204, -1); q.close(); });
        server.start(); uri = URI.create("http://localhost:" + server.getAddress().getPort() + "/");
        run(100, 2);                                    // 먼저 데워요
        for (int rate : new int[]{50, 100, 150, 180, 220}) {
            var r = run(rate, 6);
            System.out.printf("1초에 %3d개 보냄: p50 %,5dms, p95 %,5dms, p99 %,5dms, 1초에 끝난 수 %3.0f%n", rate, at(r.took, .50), at(r.took, .95), at(r.took, .99), r.took.size() / r.seconds);
        }
        System.exit(0);
    }
    record Result(List<Long> took, double seconds) {}

    /** 평균 간격은 정해져 있지만 사이가 고르지 않게 와요. 진짜 손님처럼요. */
    static Result run(int rate, int seconds) throws Exception {
        var took = Collections.synchronizedList(new ArrayList<Long>());
        var random = new Random(7);
        long began = System.nanoTime(), due = began, end = began + seconds * 1_000_000_000L;
        try (var customers = Executors.newVirtualThreadPerTaskExecutor()) {
            while (due < end) {
                sleep(due - System.nanoTime());
                long planned = due;
                customers.submit(() -> { http.send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.discarding()); return took.add((System.nanoTime() - planned) / 1_000_000); });
                due += (long) (-Math.log(1 - random.nextDouble()) * 1e9 / rate);
            }
        }
        return new Result(took.stream().sorted().toList(), (System.nanoTime() - began) / 1e9);
    }
    static long at(List<Long> sorted, double p) { return sorted.get((int) Math.ceil(p * sorted.size()) - 1); }
    static void sleep(long nanos) { if (nanos > 0) try { TimeUnit.NANOSECONDS.sleep(nanos); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
}
