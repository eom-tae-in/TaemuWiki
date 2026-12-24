package moduta;

import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.*;

/** 시험할 서비스 하나: 진짜 HTTP로 요청하고, 앱과 다른 새 연결로 DB를 확인해요. */
class Service implements AutoCloseable {
    static final Map<String, String> DBS = new LinkedHashMap<>();
    static { DBS.put("mysql", "MySQL 8.4"); DBS.put("postgres", "PostgreSQL 17"); }

    record Answer(int status, JsonNode body) {
        static final Answer NONE = new Answer(0, new ObjectMapper().createObjectNode());
        String id() { return body.path("approvalId").asString(); }
        String code() { return body.path("code").asString(); }
        @Override public String toString() { return status == 0 ? "응답 없음" : status + " " + (code().isEmpty() ? id() : code()); }
    }

    final ConfigurableApplicationContext app; final JdbcClient jdbc; final String url; final Cable cable; final String flow; final String db;
    final HttpClient http = HttpClient.newHttpClient(); final ObjectMapper json = new ObjectMapper();
    final ExecutorService clients = Executors.newCachedThreadPool();

    Service(String db, String approver, String... more) throws Exception {
        this.db = db; boolean mysql = db.equals("mysql");
        String host = System.getenv().getOrDefault("MODUTA_DB_HOST", "localhost"); int port = mysql ? 33307 : 35433;
        cable = new Cable(host, port);                             // 앱의 연결은 모두 이 전선을 지나가요
        String jdbcUrl = mysql ? "jdbc:mysql://%s:%d/moduta?useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=UTC" : "jdbc:postgresql://%s:%d/moduta?prepareThreshold=0";    // COMMIT이 늘 글자로 지나가게
        app = new SpringApplicationBuilder(ModutaApplication.class, Hooks.class).profiles(db)
                .run(Stream.concat(Stream.of("--moduta.approver=" + approver, "--server.port=0", "--logging.level.root=off",
                        "--spring.datasource.url=" + jdbcUrl.formatted("127.0.0.1", cable.port())), Stream.of(more)).toArray(String[]::new));
        jdbc = JdbcClient.create(new DriverManagerDataSource(jdbcUrl.formatted(host, port), mysql ? "root" : "moduta", mysql ? "root" : "moduta"));
        flow = app.getEnvironment().getProperty("moduta.flow", "history");
        url = "http://127.0.0.1:" + app.getEnvironment().getProperty("local.server.port");
        reset();
    }
    void reset() throws Exception {
        Hooks.beforeAttempt = c -> { }; Hooks.beforeCommit = null; Hooks.failBeforeCommit = false;
        for (String file : List.of("schema.sql", "command.sql"))
            for (String s : Files.readString(Path.of(System.getProperty("moduta.sql"), file)).replaceAll("(?m)--.*$", "").split(";\\s*(\\n|$)"))
                if (!s.isBlank()) jdbc.sql(s.strip()).update();
    }
    Answer post(String tenant, String rider, String key, String bike) { return post(tenant, rider, key, bike, Duration.ofSeconds(15)); }
    /** limit까지만 기다려요. 넘기면 손님은 결과를 모른 채 "응답 없음"을 봐요. 서버는 계속 일해요. */
    Answer post(String tenant, String rider, String key, String bike, Duration limit) {
        return send(HttpRequest.newBuilder(URI.create(target() + "/tenants/" + tenant + "/approvals")).timeout(limit)
                .header("Content-Type", "application/json").header("X-Rider", rider).header("Idempotency-Key", key)
                .POST(HttpRequest.BodyPublishers.ofString("{\"bikeId\":\"" + bike + "\"}")).build());
    }
    /** 이번 요청을 보낼 서버. 36장에서는 두 대를 번갈아 골라요. */
    String target() { return url; }
    /** 결과 조회: NOT_FOUND, PROCESSING, SUCCEEDED, REFUSED 가운데 하나. */
    String find(String tenant, String rider, String key) {
        return send(HttpRequest.newBuilder(URI.create(url + "/tenants/" + tenant + "/commands/" + key)).header("X-Rider", rider).build()).body().path("status").asString();
    }
    private Answer send(HttpRequest request) {
        try {
            var r = http.send(request, HttpResponse.BodyHandlers.ofString());
            return new Answer(r.statusCode(), json.readTree(r.body().isEmpty() ? "{}" : r.body()));
        } catch (HttpTimeoutException e) { return Answer.NONE;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    Future<Answer> later(String tenant, String rider, String key, String bike) { return clients.submit(() -> post(tenant, rider, key, bike)); }

    String bike(String tenant, String bike) {
        return jdbc.sql("SELECT bike_state, version_no FROM bike WHERE tenant_id=? AND bike_id=?").params(tenant, bike).query((r, i) -> r.getString(1) + "·" + r.getInt(2)).single();
    }
    int approvals() { return jdbc.sql("SELECT COUNT(*) FROM approval").query(Integer.class).single(); }
    /** check.sql의 두 검사가 찾은 문제의 수. 정상이면 0이에요. */
    int problems() throws Exception {
        int n = 0;
        for (String s : Files.readString(Path.of(System.getProperty("moduta.sql"), "check.sql")).replaceAll("(?m)--.*$", "").split(";\\s*(\\n|$)"))
            if (!s.isBlank()) n += jdbc.sql(s.strip()).query().listOfRows().size();
        return n;
    }
    @Override public void close() throws Exception { clients.shutdownNow(); http.close(); app.close(); cable.close(); }

    /** 시험에서만 끼우는 부품: 승인 시도 직전에 세우거나, 커밋 직전에 세우거나 실패시켜요. 책의 코드는 그대로예요. */
    @Configuration
    static class Hooks {
        static volatile Consumer<Approve> beforeAttempt = c -> { };
        static volatile Consumer<Approve> beforeCommit;            // 두 변경을 마치고 커밋하기 직전
        static volatile boolean failBeforeCommit;
        static volatile String insideBeforeFail;
        @Bean static BeanPostProcessor wrap(ObjectProvider<PlatformTransactionManager> tm, ObjectProvider<JdbcClient> jdbc) {
            return new BeanPostProcessor() {
                @Override public Object postProcessAfterInitialization(Object bean, String name) {
                    if (!(bean instanceof Approver real)) return bean;
                    return (Approver) (c, seen) -> {
                        beforeAttempt.accept(c);
                        var pause = beforeCommit; if (!failBeforeCommit && pause == null) return real.attempt(c, seen);
                        return new TransactionTemplate(tm.getObject()).execute(s -> {
                            var done = real.attempt(c, seen);           // 두 변경을 모두 한 뒤
                            if (pause != null) pause.accept(c);
                            if (!failBeforeCommit) return done;
                            insideBeforeFail = jdbc.getObject().sql("SELECT b.bike_state, b.version_no, (SELECT COUNT(*) FROM approval) FROM bike b WHERE tenant_id='A' AND bike_id='B17'")
                                    .query((r, i) -> r.getString(1) + "·" + r.getInt(2) + ", 승인 " + r.getInt(3) + "건").single();
                            throw new IllegalStateException("커밋 직전에 실패");   // 커밋하지 못해요
                        });
                    };
                }
            };
        }
    }
    /** n명이 모두 읽은 뒤에 함께 시도하게 해요. */
    static Consumer<Approve> together(int n) {
        var gate = new CyclicBarrier(n);
        return c -> { try { gate.await(5, TimeUnit.SECONDS); } catch (Exception e) { throw new IllegalStateException(e); } };
    }
    /** 같은 키 둘을 겹치게 해요. 예약하는 흐름은 하나만 여기까지 오니, 둘째가 기록을 보고 기다릴 만큼만 멈춰요. */
    Consumer<Approve> sameKeyTogether() {
        return flow.equals("history") ? together(2) : c -> pause(400);
    }
    static void pause(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); } }
}
