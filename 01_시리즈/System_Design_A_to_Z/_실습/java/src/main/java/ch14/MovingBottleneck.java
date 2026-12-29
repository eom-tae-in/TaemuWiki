package ch14;

import static lab.Lab.*;

import com.sun.management.OperatingSystemMXBean;
import com.sun.net.httpserver.HttpServer;
import java.lang.management.ManagementFactory;
import java.net.*;
import java.net.http.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import javax.sql.DataSource;

/** 요청 하나가 장치 회사를 100ms 기다리고 DB 연결을 잠깐 써요. 스레드를 늘리면 어디서 기다리게 될까요? */
public class MovingBottleneck {
    static final int RATE = 800, SECONDS = 3, POOL = 10;
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    record Seen(double thread, double conn, double total, boolean ok) {}

    // #region work
    static Seen handle(long arrived, URI device, DataSource db, double query) {
        long began = System.nanoTime();                          // 스레드를 얻은 때
        long asked = 0, got = 0; boolean ok = false;
        try {
            http.send(HttpRequest.newBuilder(device).build(),
                HttpResponse.BodyHandlers.discarding());         // 장치 회사 100ms
            asked = System.nanoTime();
            try (var c = db.getConnection()) {                   // 연결을 얻은 때
                got = System.nanoTime();
                one(c, "SELECT pg_sleep(?)::text", query);       // DB 20ms
            }
            ok = true;
        } catch (Exception e) { got = System.nanoTime(); }       // 1초 안에 연결을 못 얻음
        long done = System.nanoTime();
        return new Seen(ms(arrived, began), ms(asked, got), ms(arrived, done), ok);
    }
    // #endregion
    static double ms(long a, long b) { return (b - a) / 1e6; }

    static void run(String title, Supplier<ExecutorService> threads, URI device, double query) throws Exception {
        var seen = new ConcurrentLinkedQueue<Seen>(); var os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        var set = new com.zaxxer.hikari.HikariConfig(); set.setJdbcUrl(pgUrl()); set.setMaximumPoolSize(POOL); set.setConnectionTimeout(1000);
        try (var db = new com.zaxxer.hikari.HikariDataSource(set)) {
            Thread.sleep(500);
            long start = System.nanoTime(), cpu = os.getProcessCpuTime(), end;
            try (var workers = threads.get()) {
                for (int i = 0; i < RATE * SECONDS; i++) {
                    long due = start + i * 1_000_000_000L / RATE;
                    while (System.nanoTime() < due) Thread.sleep(0, 200_000);
                    workers.submit(() -> seen.add(handle(due, device, db, query)));
                }
            }
            end = System.nanoTime();
            long ok = seen.stream().filter(Seen::ok).count(); double sec = (end - start) / 1e9;
            say("%-14s %4.0f/s  %6.0fms  %5.0fms  %6.0fms  %5d건  %3.0f%%", title, ok / sec, mean(seen.stream().map(Seen::thread).toList()),
                mean(seen.stream().map(Seen::conn).toList()), percentile(seen.stream().map(Seen::total).toList(), 99), seen.size() - ok,
                100.0 * (os.getProcessCpuTime() - cpu) / (end - start) / os.getAvailableProcessors());
        }
    }

    public static void main(String[] a) throws Exception {
        var device = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 1024); device.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        device.createContext("/", x -> { try (x) { Thread.sleep(100); x.sendResponseHeaders(204, -1); } catch (InterruptedException e) { throw new java.io.IOException(e); } });
        device.start(); var uri = URI.create("http://127.0.0.1:" + device.getAddress().getPort() + "/");
        say("초당 %d건씩 %d초, DB 연결 %d개", RATE, SECONDS, POOL);
        say("                끝낸 속도  스레드 앞  연결 앞   전체 p99    실패   CPU");
        run("스레드 10", () -> Executors.newFixedThreadPool(10), uri, 0.020);
        run("스레드 100", () -> Executors.newFixedThreadPool(100), uri, 0.020);
        run("가상 스레드", Executors::newVirtualThreadPerTaskExecutor, uri, 0.020);
        run("가상, 조회 10ms", Executors::newVirtualThreadPerTaskExecutor, uri, 0.010);
        System.exit(0);
    }
}
