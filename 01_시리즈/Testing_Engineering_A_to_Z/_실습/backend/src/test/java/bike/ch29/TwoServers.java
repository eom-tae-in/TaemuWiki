package bike.ch29;

import bike.*;
import broken.ch29.OneJvmApp;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

/** 자바 프로세스 둘을 띄워 같은 MySQL에 붙이고, 같은 자전거를 두 서버에 동시에 요청해요. */
public class TwoServers {
    static final HttpClient http = HttpClient.newHttpClient();
    static final int ROUNDS = 100;

    public static void main(String[] args) throws Exception {
        try (var db = new MySQLContainer("mysql:8.4")) {
            db.start();
            var jdbc = JdbcClient.create(new DriverManagerDataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword()));
            for (Class<?> app : List.of(OneJvmApp.class, BikeApplication.class)) {
                var servers = new ArrayList<Process>();
                try {
                    int a = start(app, db, servers), b = start(app, db, servers);
                    String name = app == BikeApplication.class ? "DB가 확인하는 코드" : "synchronized 결함";
                    System.out.printf("%s, 서버 하나: %d번 중 %d번 두 명이 빌림%n", name, ROUNDS, race(jdbc, a, a));
                    System.out.printf("%s, 서버 둘: %d번 중 %d번 두 명이 빌림%n", name, ROUNDS, race(jdbc, a, b));
                } finally { for (Process p : servers) { p.destroy(); p.waitFor(20, TimeUnit.SECONDS); } }
            }
        }
    }

    // #region race
    static int race(JdbcClient jdbc, int first, int second) throws Exception {
        int both = 0;
        for (int i = 0; i < ROUNDS; i++) {
            Seed.reset(jdbc);
            var u1 = send(first, "U1", "k" + i);
            var u2 = send(second, "U2", "k" + i);
            var status = List.of(u1.get(10, TimeUnit.SECONDS), u2.get(10, TimeUnit.SECONDS));
            if (status.equals(List.of(201, 201))) both++;
            else if (!Set.copyOf(status).equals(Set.of(201, 409))) throw new AssertionError(status);
        }
        return both;
    }
    // #endregion
    static CompletableFuture<Integer> send(int port, String rider, String key) {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tenants/A/approvals")).header("Content-Type", "application/json")
                .header("Authorization", "Bearer test-" + rider).header("Idempotency-Key", key).POST(HttpRequest.BodyPublishers.ofString(Json.B17)).build();
        return http.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenApply(HttpResponse::statusCode);
    }

    static int start(Class<?> app, MySQLContainer db, List<Process> servers) throws Exception {
        int port;
        try (var s = new ServerSocket(0)) { port = s.getLocalPort(); }
        var b = new ProcessBuilder("java", "-Xmx256m", "-XX:TieredStopAtLevel=1", "-cp", System.getProperty("java.class.path"), app.getName(), "--server.port=" + port,
                "--spring.datasource.url=" + db.getJdbcUrl(), "--spring.datasource.username=" + db.getUsername(), "--spring.datasource.password=" + db.getPassword(), "--logging.level.root=ERROR");
        servers.add(b.redirectErrorStream(true).redirectOutput(java.nio.file.Files.createTempFile("server", ".log").toFile()).start());
        for (long end = System.nanoTime() + 90_000_000_000L; ; Thread.sleep(200)) {
            try (var s = new Socket("localhost", port)) { return port; } catch (java.io.IOException notYet) { if (System.nanoTime() > end) throw new AssertionError(app.getSimpleName() + "가 뜨지 않음"); }
        }
    }
}
