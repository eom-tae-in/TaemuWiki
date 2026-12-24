import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 연습문제 37. 3번 좌석은 아무도 못 사고 7번 좌석은 두 번 파는 서버예요. */
public class Seats {
    static final Map<String, AtomicInteger> sold = new ConcurrentHashMap<>();

    public static void main(String[] args) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("localhost", 0), 100);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/seats/", q -> {
            String seat = q.getRequestURI().getPath().substring(7);
            int most = switch (seat) { case "3" -> 0; case "7" -> 2; default -> 1; };          // 심은 결함
            var n = sold.computeIfAbsent(seat, s -> new AtomicInteger());
            boolean won = n.getAndUpdate(old -> old < most ? old + 1 : old) < most;
            q.sendResponseHeaders(won ? 201 : 409, -1); q.close();
        });
        server.start();
        for (String each : new String[]{"", "yes"}) {
            sold.clear();
            System.out.println(each.isEmpty() ? "[문제의 스크립트]" : "[좌석마다 확인]");
            var p = new ProcessBuilder("docker", "run", "--rm", "--network", "host", "-v", Path.of("answers").toAbsolutePath() + ":/k6:ro", "-e", "K6_NO_USAGE_REPORT=true",
                    "-e", "APP=http://localhost:" + server.getAddress().getPort(), "-e", "EACH=" + each, "grafana/k6:2.4.0", "run", "--quiet", "--no-color", "/k6/seats.js").redirectErrorStream(true).start();
            new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.isBlank() && !l.startsWith("time=")).forEach(System.out::println);
            System.out.println("k6 종료 코드 " + p.waitFor());
        }
        var odd = new TreeMap<String, Integer>();
        sold.forEach((seat, n) -> { if (n.get() != 1) odd.put(seat, n.get()); });
        System.out.println("서버의 장부에서 한 번 팔리지 않은 좌석과 팔린 횟수: " + odd);
        System.exit(0);
    }
}
