package ch17;

import static kit.Kit.*;

import ch17.app.*;
import ch17.in.ReturnController;
import ch17.out.*;
import java.net.URI;
import java.net.http.*;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** 부르는 쪽 둘(시험, 진짜 HTTP) × 저장하는 쪽 둘(메모리, JDBC). 가운데의 CloseRental은 한 벌이에요. */
public class FourWays {
    static final Instant AT = Instant.parse("2026-03-31T14:59:59.999Z");

    static Rentals memory() { var m = new MemoryRentals(); m.seed("A", "R1"); m.seed("B", "R1"); return m; }
    static Rentals jdbc() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:ch17_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1"); var db = JdbcClient.create(ds);
        db.sql("CREATE TABLE rental(tenant VARCHAR(4), id VARCHAR(32), at_ms BIGINT, PRIMARY KEY(tenant,id))").update(); db.sql("INSERT INTO rental VALUES('A','R1',NULL),('B','R1',NULL)").update();
        return new JdbcRentals(db);
    }

    @SpringBootConfiguration @EnableAutoConfiguration(excludeName = {"org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration", "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration", "org.springframework.modulith.events.jdbc.JdbcEventPublicationAutoConfiguration", "org.springframework.modulith.events.config.EventPublicationAutoConfiguration"})
    @Import(ReturnController.class)
    static class Web {
        static Rentals chosen;
        //#region wiring
        @Bean
        ReturnRental returnRental() { return new CloseRental(chosen); }
        //#endregion
    }

    public static void main(String[] args) throws Exception {
        List<Object[]> asks = List.of(new Object[]{"R1", AT}, new Object[]{"R1", AT}, new Object[]{"R1", AT.plusMillis(1)}, new Object[]{"R9", AT});
        int[] w = {24, 14, 14, 18}; row(w, "부르는 쪽 / 저장하는 쪽", "처음", "같은 시각", "다른 시각", "없는 대여");
        for (var store : List.of(Map.entry("메모리", memory()), Map.entry("JDBC(H2)", jdbc()))) {
            var core = new CloseRental(store.getValue());
            var cells = new java.util.ArrayList<Object>(List.of("시험 / " + store.getKey())); for (var a : asks) cells.add(core.close("A", (String) a[0], (Instant) a[1])); row(w, cells.toArray());
        }
        for (var store : List.of(Map.entry("메모리", memory()), Map.entry("JDBC(H2)", jdbc()))) {
            Web.chosen = store.getValue(); var app = new SpringApplication(Web.class); app.setBannerMode(org.springframework.boot.Banner.Mode.OFF);
            try (var ctx = (ServletWebServerApplicationContext) app.run("--server.port=0", "--logging.level.root=ERROR"); var http = HttpClient.newHttpClient()) {
                var cells = new java.util.ArrayList<Object>(List.of("HTTP / " + store.getKey()));
                for (var a : asks) {
                    var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + ctx.getWebServer().getPort() + "/tenants/A/rentals/" + a[0] + "/return")).header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString("{\"returnedAt\":\"" + a[1] + "\"}")).build();
                    cells.add(http.send(req, BodyHandlers.ofString()).statusCode());
                }
                row(w, cells.toArray());
            }
        }
    }
}
