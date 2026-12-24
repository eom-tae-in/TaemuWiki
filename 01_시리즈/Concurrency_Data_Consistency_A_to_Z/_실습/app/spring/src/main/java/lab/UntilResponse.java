package lab;

import jakarta.persistence.*;
import jakarta.servlet.*;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.bind.annotation.*;

/** 진짜 HTTP 요청 하나가 들어와서 나갈 때까지, 일이 일어난 순서를 적어요. */
@Configuration @EnableAutoConfiguration @EntityScan(basePackageClasses = Dock.class)
@Import({UntilResponse.Taking.class, UntilResponse.Api.class})
public class UntilResponse {
    static final List<String> events = Collections.synchronizedList(new ArrayList<>());
    @Service
    static class Taking {
        @PersistenceContext EntityManager em;
        @Transactional
        synchronized int takeOne(boolean flushNow) {
            events.add("자물쇠 얻음");
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { events.add("커밋"); }
            });
            var dock = em.find(Dock.class, 1);
            dock.takeOne(); events.add("값 바꿈");
            if (flushNow) em.flush();
            events.add("메서드 끝, 자물쇠 놓음");
            return dock.bikes;
        }
    }
    @RestController
    static class Api {
        final Taking taking;
        Api(Taking taking) { this.taking = taking; }
        @PostMapping("/docks/1/take")
        String take(@RequestParam boolean flush) { int left = taking.takeOne(flush); events.add("컨트롤러가 돌려줌"); return "남은 자전거 " + left; }
    }
    @Bean HibernatePropertiesCustomizer log() {
        return p -> p.put("hibernate.session_factory.statement_inspector", (StatementInspector) sql -> { if (sql.startsWith("update")) events.add("UPDATE 보냄"); return sql; });
    }

    public static void main(String[] args) throws Exception {
        Lab.both(UntilResponse.class, (app, lab) -> {
            String port = app.getEnvironment().getProperty("local.server.port");
            for (boolean flush : new boolean[]{false, true}) {
                lab.reset("dock.sql"); events.clear();
                try (var http = HttpClient.newHttpClient()) {
                    var r = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/docks/1/take?flush=" + flush))
                            .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
                    events.add("손님이 응답 받음: " + r.body());
                }
                Lab.say("%s", flush ? "메서드 안에서 flush()를 부르면" : "그냥 두면");
                Lab.say("  %s", String.join(" → ", events));
                Lab.must(events.indexOf("커밋") > events.indexOf("메서드 끝, 자물쇠 놓음"), "커밋이 나중이어야 해요");
            }
        }, "spring.main.web-application-type=servlet", "server.port=0", "server.address=127.0.0.1");
    }
}
