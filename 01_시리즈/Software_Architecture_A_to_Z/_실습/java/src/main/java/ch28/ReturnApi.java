package ch28;

import static kit.Kit.*;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import kit.Ride;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;
import org.springframework.context.annotation.Bean;
import ride.rental.RentalReturned;
import ride.rental.ReturnBike;
import tools.jackson.databind.json.JsonMapper;

/** 기준 코드의 자바 계약을 HTTP와 이벤트 JSON으로 옮겨요. contracts/의 문서와 짝이에요. */
public class ReturnApi {
    /** 답이 없는 앱에 보여 줄 모양. 기준 코드의 타입을 그대로 내보내지 않아요. */
    //#region shapes
    record ReturnRequest(String lockEventId, Instant returnedAt) { }

    /** reward는 "지급됨"이 아니에요. 대여가 아는 것은 넘겼는지까지예요. */
    record RentalView(String rentalId, String state, Instant returnedAt,
                      String reward) { }
    //#endregion

    @RestController
    record Rentals(ReturnBike returns, Ride ride) {
        //#region command
        /** 명령: 해 달라는 부탁. 거절할 수 있어요. */
        @PostMapping("/tenants/{t}/rentals/{r}/returns")
        RentalView close(@PathVariable String t, @PathVariable String r,
                         @RequestBody ReturnRequest q) {
            returns.close(t, r, q.lockEventId(), q.returnedAt());
            return view(t, r);
        }

        /** 묻기: 몇 번을 물어도 아무것도 안 바뀌어요. */
        @GetMapping("/tenants/{t}/rentals/{r}")
        RentalView view(@PathVariable String t, @PathVariable String r) {
            return find(t, r);
        }
        //#endregion

        private RentalView find(String t, String r) {
            var at = ride.rental.queryForObject("SELECT at_ms FROM rental WHERE tenant=? AND rental_id=?", Long.class, t, r);
            if (at == null) return new RentalView(r, "RIDING", null, "NONE");
            boolean handed = Boolean.TRUE.equals(ride.rental.queryForObject("SELECT delivered FROM outbox WHERE tenant=? AND rental_id=?", Boolean.class, t, r));
            return new RentalView(r, "RETURNED", Instant.ofEpochMilli(at), handed ? "HANDED_OVER" : "WAITING");
        }
    }

    @RestControllerAdvice
    static class Refusals {
        //#region refuse
        @ExceptionHandler(EmptyResultDataAccessException.class)
        ProblemDetail unknown() {
            return problem(404, "unknown-rental", "그런 대여가 없어요", "no");
        }
        @ExceptionHandler(IllegalStateException.class)
        ProblemDetail conflict() {
            return problem(409, "return-conflict",
                    "다른 시각으로 이미 반납됐어요", "no");
        }
        @ExceptionHandler(IllegalArgumentException.class)
        ProblemDetail invalid() {
            return problem(400, "invalid-request", "번호나 시각이 약속과 달라요", "no");
        }
        //#endregion
    }
    /** retry는 우리가 더한 칸이에요. 같은 요청을 그대로 다시 보내도 되는지 알려요. */
    static ProblemDetail problem(int status, String code, String title, String retry) {
        var p = ProblemDetail.forStatus(HttpStatus.valueOf(status));
        p.setType(URI.create("https://ride.example/problems/" + code)); p.setTitle(title); p.setProperty("retry", retry); return p;
    }

    //#region event
    /** 이벤트: 있었던 일. 봉투(번호, 원천, 종류)와 내용을 나눠요. */
    static Map<String, Object> envelope(RentalReturned e) {
        var data = Map.of("tenant", e.tenant(), "rentalId", e.rentalId(),
                "rider", e.rider(), "returnedAt", e.returnedAt().toString());
        return Map.of("specversion", "1.0", "id", e.eventId(),
                "source", "/tenants/" + e.tenant() + "/rental",
                "type", "com.example.ride.rental-returned.v1",
                "time", e.returnedAt().toString(),
                "datacontenttype", "application/json", "data", data);
    }
    //#endregion

    @SpringBootConfiguration @EnableAutoConfiguration(excludeName = {"org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration", "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration", "org.springframework.modulith.events.config.EventPublicationAutoConfiguration", "org.springframework.modulith.events.jdbc.JdbcEventPublicationAutoConfiguration"})
    static class App { static Ride ride; @Bean Rentals rentals() { return new Rentals(ride.returns, ride); } @Bean Refusals refusals() { return new Refusals(); } }

    static final HttpClient http = HttpClient.newHttpClient(); static String base; static final int[] W = {34, 6, 26};
    static final Path OUT = Path.of(".runtime/contracts");

    static void ask(String what, String file, String method, String path, String body) throws IOException, InterruptedException {
        var q = HttpRequest.newBuilder(URI.create(base + path)).header("Content-Type", "application/json").method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)).build();
        var a = http.send(q, BodyHandlers.ofString()); var j = JsonMapper.shared().readTree(a.body());
        String s = a.statusCode() < 300 ? j.path("state").asString() + ", 보상 " + j.path("reward").asString() : j.path("type").asString().replaceFirst(".*/", "") + ", 다시 " + j.path("retry").asString();
        row(W, what, a.statusCode(), s);
        Files.writeString(OUT.resolve(file + ".json"), JsonMapper.shared().writeValueAsString(Map.of("status", a.statusCode(), "contentType", a.headers().firstValue("Content-Type").orElse(""), "body", j)));
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(OUT); String at = "2026-03-31T14:59:59.999Z", ask = "{\"lockEventId\":\"%s\",\"returnedAt\":\"%s\"}";
        try (var ride = new Ride()) {
            App.ride = ride;
            try (var web = new SpringApplicationBuilder(App.class).properties("server.port=0", "spring.main.banner-mode=off", "logging.level.root=error").run()) {
                base = "http://127.0.0.1:" + web.getEnvironment().getProperty("local.server.port");
                String r1 = "/tenants/A/rentals/R1";
                row(W, "보낸 것", "상태", "답");
                ask("묻기: 반납 전", "view-riding", "GET", r1, null);
                ask("반납해 주세요 (E1)", "return-ok", "POST", r1 + "/returns", ask.formatted("E1", at));
                ask("같은 부탁을 한 번 더 (E1)", "return-again", "POST", r1 + "/returns", ask.formatted("E1", at));
                ask("다른 시각으로 부탁 (E9)", "return-conflict", "POST", r1 + "/returns", ask.formatted("E9", "2026-03-31T15:00:00Z"));
                ask("없는 대여를 부탁", "return-unknown", "POST", "/tenants/A/rentals/R404/returns", ask.formatted("E5", at));
                ask("빈칸이 든 번호로 부탁", "return-invalid", "POST", "/tenants/B/rentals/R1/returns", ask.formatted("E 1", at));
                var fact = ride.pending.find("A", "E1").orElseThrow();
                Files.writeString(OUT.resolve("event.json"), JsonMapper.shared().writeValueAsString(envelope(fact)));
                ride.relay.deliver("A", "E1");
                ask("묻기: 보상에 넘긴 뒤", "view-handed", "GET", r1, null);
                say(""); say("[보낸 이벤트]");
                say(JsonMapper.builder().configure(tools.jackson.databind.SerializationFeature.INDENT_OUTPUT, true).configure(tools.jackson.databind.SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true).build().writeValueAsString(envelope(fact)));
            }
        }
    }
}
