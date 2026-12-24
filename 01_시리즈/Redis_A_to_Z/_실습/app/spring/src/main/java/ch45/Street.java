package ch45;

import bike.approval.Ids;
import boot.Boot;
import lab.*;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.*;

import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

import static lab.Lab.pause;

/** 승인 실험이 함께 쓰는 거리. 진짜 HTTP로 묻는 손님과, 앱을 거치지 않는 검사가 있어요. */
public final class Street implements AutoCloseable {
    /** 읽기 쉬운 승인 번호. 번호를 만들 때 실험이 끼어들 수 있어요. */
    @Configuration public static class Names {
        static volatile Runnable ready = () -> { };
        @Bean @Primary Ids shortIds(org.springframework.jdbc.core.simple.JdbcClient db) {
            return () -> { String id = "R" + (db.sql("SELECT COUNT(*) FROM approval").query(Integer.class).single() + 1); ready.run(); return id; };
        }
    }
    public record Said(int status, String body) {
        String id() { var m = java.util.regex.Pattern.compile("\"id\":\"([^\"]+)\"").matcher(body); return m.find() ? m.group(1) : null; }
        @Override public String toString() {
            if (status == 0) return "답 없음";
            var m = java.util.regex.Pattern.compile("\"(?:why|id)\":\"([^\"]+)\"(?:,\"version\":(\\d+))?").matcher(body);
            return status + (m.find() ? " " + m.group(1) + (m.group(2) == null ? "" : " 버전 " + m.group(2)) : "");
        }
    }
    public final Lab lab = Lab.redis("--maxmemory-policy", "noeviction"); public final Db db;
    private final List<ConfigurableApplicationContext> apps = new ArrayList<>();
    public Street(String schema) throws Exception { this(schema, "INSERT INTO bike VALUES ('A','B17','AVAILABLE',7),('A','B18','AVAILABLE',7),('B','B17','AVAILABLE',7);\nINSERT INTO rider VALUES ('A','U1'),('A','U2'),('B','U9')"); }
    public Street(String schema, String seed) throws Exception { db = Db.mysql(schema, 10).run(Files.readString(Path.of("app/service/src/main/resources/schema.sql"))).run(seed); }

    /** 서버를 한 대 켜고 포트를 돌려줘요. */
    public int server(String... props) {
        var all = new ArrayList<>(List.of("spring.main.sources=" + Names.class.getName(), "spring.data.redis.timeout=200ms", "spring.data.redis.connect-timeout=200ms", "bike.relay.on=false")); all.addAll(List.of(props));
        var app = Boot.web(lab.port, db, bike.BikeApplication.class, all.toArray(String[]::new)); apps.add(app);
        int port = Integer.parseInt(app.getEnvironment().getProperty("local.server.port"));
        for (int i = 0; i < 20 && ask(port, "GET", "/A/bikes/none", null, null, "").status() != 404; i++) pause(50);   // 첫 요청은 준비하느라 느려요
        return port;
    }
    public ConfigurableApplicationContext app(int i) { return apps.get(i); }
    private static HttpClient fresh() { return HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(1)).build(); }

    // #region customer
    /** 손님의 앱. 1초 안에 답이 없으면 "답 없음"이에요. 됐는지 안 됐는지는 몰라요. */
    static Said ask(int port, String method, String path, String rider, String key, String body) {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(1)).header("Content-Type", "application/json");
        if (rider != null) request.header("X-Rider", rider).header("Idempotency-Key", key);
        try (var http = fresh()) {
            var r = http.send(request.method(method, HttpRequest.BodyPublishers.ofString(body))
                    .build(), HttpResponse.BodyHandlers.ofString());
            return new Said(r.statusCode(), r.body());
        } catch (Exception lost) { return new Said(0, ""); }
    }
    // #endregion
    static Said approve(int port, String tenant, String rider, String key, String bike) { return ask(port, "POST", "/" + tenant + "/approvals", rider, key, "{\"bike\":\"" + bike + "\"}"); }
    static Said giveBack(int port, String tenant, String bike, int version) { return ask(port, "POST", "/" + tenant + "/returns", null, null, "{\"bike\":\"" + bike + "\",\"version\":" + version + "}"); }
    static String look(int port, String tenant, String bike) {
        var s = ask(port, "GET", "/" + tenant + "/bikes/" + bike, null, null, ""); var m = java.util.regex.Pattern.compile("\"version\":(\\d+),\"state\":\"(\\w+)\"").matcher(s.body());
        return m.find() ? m.group(1) + ":" + m.group(2) : s.status() == 0 ? "답 없음" : "" + s.status();
    }
    String source(String tenant, String bike) { return db.one("SELECT CONCAT(version_no, ':', bike_state) FROM bike WHERE tenant_id = ? AND bike_id = ?", tenant, bike); }

    /** 앱을 거치지 않고 MySQL의 명령줄 도구로 물어요. verify/ledger.sql의 여섯 줄이에요. */
    List<String> audit() throws Exception {
        var p = new ProcessBuilder("docker", "exec", "-i", "-e", "MYSQL_PWD=lab", "redis-atoz-mysql", "mysql", "-uroot", "--default-character-set=utf8mb4", "-N", db.schema).redirectInput(Path.of("verify/ledger.sql").toFile()).start();
        return new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).strip().lines().map(l -> l.replace("\t", ": ")).toList();
    }
    @Override public void close() { for (var a : apps) a.close(); db.close(); lab.close(); }
}
