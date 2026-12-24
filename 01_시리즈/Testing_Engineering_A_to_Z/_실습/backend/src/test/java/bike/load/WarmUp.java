package bike.load;

import bike.BikeApplication;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import java.net.*;
import java.net.http.*;
import java.util.*;

/** 막 켠 앱에 같은 요청을 하나씩 4,000번 보내고, 구간마다 걸린 시간을 세요. */
public class WarmUp {
    static final HttpClient http = HttpClient.newHttpClient();

    public static void main(String[] args) throws Exception {
        try (var db = new MySQLContainer("mysql:8.4")) {
            db.start();
            try (var app = Server.start(BikeApplication.class, db)) {
                K6Run.jdbc = JdbcClient.create(new DriverManagerDataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword()));
                K6Run.seed(1);
                var request = HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/tenants/A/approvals")).header("Content-Type", "application/json")
                        .header("Authorization", "Bearer test-L1").header("Idempotency-Key", "k1").POST(HttpRequest.BodyPublishers.ofString("{\"bikeId\":\"P1\"}")).build();
                double[] ms = new double[4_000];
                for (int i = 0; i < ms.length; i++) {
                    long t = System.nanoTime();
                    if (http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode() != 201) throw new AssertionError();
                    ms[i] = (System.nanoTime() - t) / 1e6;
                }
                int from = 0;
                for (int to : new int[]{1, 10, 100, 1_000, 4_000}) {
                    double[] part = Arrays.copyOfRange(ms, from, to); Arrays.sort(part);
                    System.out.printf("%,5d번째부터 %,5d번째까지: 가운데 %.1fms, p95 %.1fms%n", from + 1, to, part[(part.length - 1) / 2], part[(int) Math.ceil(.95 * part.length) - 1]);
                    from = to;
                }
                double[] all = ms.clone(); Arrays.sort(all); double[] warm = Arrays.copyOfRange(ms, 1_000, 4_000); Arrays.sort(warm);
                double[] first = Arrays.copyOf(ms, 100); Arrays.sort(first);
                System.out.printf("처음 100번으로 구한 p95 %.1fms, 데운 뒤 3,000번으로 구한 p95 %.1fms%n", first[94], warm[2_849]);
            }
        }
    }
}
