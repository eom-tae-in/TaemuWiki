package bike.load;

import bike.BikeApplication;
import broken.ch37.UncheckedApp;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import java.net.*;
import java.net.http.*;
import java.util.*;

/** 새 버전을 옆에 켜고 짧게 점검해요. 이상하면 손님을 보내지 않고 옛 버전에 그대로 둬요. */
public class Smoke {
    static final HttpClient http = HttpClient.newHttpClient();
    static JdbcClient jdbc;

    public static void main(String[] args) throws Exception {
        try (var db = new MySQLContainer("mysql:8.4")) {
            db.start();
            jdbc = K6Run.jdbc = JdbcClient.create(new DriverManagerDataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword()));
            try (var old = Server.start(BikeApplication.class, db)) {
                K6Run.seed(3);
                System.out.println("[옛 버전]"); int live = smoke(old.port(), "P1", "점검-1") ? old.port() : 0;
                System.out.println("[새 버전, 손님을 보내기 전]");
                try (var fresh = Server.start(UncheckedApp.class, db)) {
                    boolean ok = smoke(fresh.port(), "P2", "점검-2");
                    // #region switch
                    if (ok) live = fresh.port();
                    // #endregion
                    System.out.println(ok ? "새 버전으로 바꿔요" : "바꾸지 않고 새 버전을 꺼요");
                }
                System.out.println("[손님이 보는 버전, 새 버전을 끈 뒤]"); smoke(live, "P3", "점검-3");
                System.out.println("점검용 자전거의 승인 " + K6Run.one("SELECT COUNT(*) FROM approval WHERE bike_id IN ('P1','P2','P3')") + "건, 한 대에 두 번 " + K6Run.one("SELECT COUNT(*) FROM (SELECT bike_id FROM approval GROUP BY bike_id HAVING COUNT(*) > 1) t") + "대");
            }
        }
    }

    // #region smoke
    static boolean smoke(int port, String bike, String key) throws Exception {
        var ok = new ArrayList<Boolean>();
        ok.add(is("로그인 없이 부르면 401", 401,
                send(port, null, key, bike).statusCode()));
        ok.add(is("없는 자전거는 404", 404,
                send(port, "L1", key + "-없음", "NONE").statusCode()));
        var first = send(port, "L1", key, bike);
        ok.add(is("점검용 자전거 승인", 201, first.statusCode()));
        var again = send(port, "L1", key, bike);
        ok.add(is("같은 요청에 같은 답", first.body(), again.body()));
        return !ok.contains(false);
    }
    // #endregion
    static boolean is(String name, Object expected, Object actual) {
        boolean ok = expected.equals(actual);
        System.out.println((ok ? "✓ " : "✕ ") + name + (ok ? "" : ": " + actual));
        return ok;
    }
    static HttpResponse<String> send(int port, String rider, String key, String bike) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tenants/A/approvals")).header("Content-Type", "application/json")
                .header("Idempotency-Key", java.net.URLEncoder.encode(key, java.nio.charset.StandardCharsets.UTF_8)).POST(HttpRequest.BodyPublishers.ofString("{\"bikeId\":\"" + bike + "\"}"));
        if (rider != null) b.header("Authorization", "Bearer test-" + rider);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }
}
