package bike.load;

import bike.BikeApplication;
import broken.ch37.UncheckedApp;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** 진짜 앱과 MySQL에 k6로 부하를 보내고, 끝난 뒤 새 연결로 DB를 확인해요. */
public class K6Run {
    static final Path SCRIPTS = Path.of("../load/k6").toAbsolutePath().normalize();
    static JdbcClient jdbc;

    public static void main(String[] args) throws Exception {
        try (var db = new MySQLContainer("mysql:8.4")) {
            db.start();
            jdbc = JdbcClient.create(new DriverManagerDataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword()));
            try (var good = Server.start(BikeApplication.class, db)) {
                seed(500); k6(null, good, "many-bikes.js");                 // 먼저 데워요. 이 결과는 버려요
                run("백 명이 한 대를 두고", good, "one-bike.js");
                run("백 명이 한 대를 두고, 예상한 409를 알려 주지 않음", good, "one-bike.js", "KNOWN=no", "RULES=no");
                run("한 명이 같은 요청을 백 번", good, "same-key.js");
                run("자전거마다 한 명씩, 1초에 50개", good, "many-bikes.js");
                run("자전거마다 한 명씩, 1초에 2,000개, 보낼 사람은 둘", good, "many-bikes.js", "RATE=2000", "VUS=2", "DROPS=ok");
                run("같은 부하, 시작하지 못한 수도 확인", good, "many-bikes.js", "RATE=2000", "VUS=2");
            }
            try (var bad = Server.start(UncheckedApp.class, db)) {
                run("같은 요청을 못 알아보는 결함, check만 있음", bad, "same-key.js", "RULES=no");
                run("같은 요청을 못 알아보는 결함, 임계값도 있음", bad, "same-key.js");
                run("확인하지 않는 결함, 허술한 스크립트", bad, "one-bike-loose.js");
                run("확인하지 않는 결함, 승인 수도 확인", bad, "one-bike.js");
            }
        }
    }

    static void run(String name, Server app, String script, String... env) throws Exception {
        seed(script.startsWith("many") ? 20_000 : 1);
        System.out.println("[" + name + "]");
        k6(System.out, app, script, env);
        // #region ledger
        int approvals = one("SELECT COUNT(*) FROM approval");
        int twice = one("SELECT COUNT(*) FROM (SELECT bike_id FROM approval"
                + " GROUP BY tenant_id, bike_id HAVING COUNT(*) > 1) t");
        int held = one("SELECT COUNT(*) FROM bike WHERE bike_state = 'HELD'");
        System.out.printf("DB: 승인 %,d건, 빌려준 자전거 %,d대, "
                + "두 번 넘게 승인된 자전거 %d대%n%n", approvals, held, twice);
        // #endregion
    }
    static int one(String sql) { return jdbc.sql(sql).query(Integer.class).single(); }

    static void seed(int bikes) {
        for (String table : new String[]{"attempt_log", "approval", "bike"}) jdbc.sql("DELETE FROM " + table).update();
        for (int from = 1; from <= bikes; from += 1_000) {
            var rows = new StringJoiner(",");
            for (int i = from; i < from + 1_000 && i <= bikes; i++) rows.add("('A','P" + i + "','AVAILABLE',7)");
            jdbc.sql("INSERT INTO bike VALUES " + rows).update();
        }
    }
    static void k6(java.io.PrintStream out, Server app, String script, String... env) throws Exception {
        var c = new ArrayList<>(List.of("docker", "run", "--rm", "--network", "host", "-v", SCRIPTS + ":/k6:ro", "-e", "K6_NO_USAGE_REPORT=true", "-e", "APP=http://localhost:" + app.port()));
        for (String e : env) c.addAll(List.of("-e", e));
        c.addAll(List.of("grafana/k6:2.4.0", "run", "--quiet", "--no-color", "/k6/" + script));
        var p = new ProcessBuilder(c).redirectErrorStream(true).start();
        String text = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                .lines().filter(l -> !l.isBlank() && !l.startsWith("time=")).collect(java.util.stream.Collectors.joining("\n"));       // k6의 알림 줄은 빼요
        int code = p.waitFor();
        if (out != null) out.println(text + "\nk6 종료 코드 " + code);
    }
}
