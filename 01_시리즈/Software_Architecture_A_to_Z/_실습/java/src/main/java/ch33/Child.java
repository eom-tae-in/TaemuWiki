package ch33;

import java.util.List;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/** Kill이 따로 띄우는 프로그램. die=true면 커밋이 끝난 바로 뒤에 프로세스를 진짜로 끝내요. */
@SpringBootConfiguration
@EnableAutoConfiguration(excludeName = {"org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration", "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration"})
public class Child {
    public record Returned(String rentalId) { }
    static boolean die;
    static void pay(JdbcTemplate db, String id) { if (die) Runtime.getRuntime().halt(137); db.update("INSERT INTO ledger VALUES(?, 200)", id); }

    public static class Returns {
        final JdbcTemplate db; final ApplicationEventPublisher events; final boolean outbox;
        public Returns(JdbcTemplate db, ApplicationEventPublisher events, boolean outbox) { this.db = db; this.events = events; this.outbox = outbox; }
        @Transactional public void close(String id) { db.update("INSERT INTO rental VALUES(?)", id); if (outbox) db.update("INSERT INTO todo VALUES(?, false)", id); else events.publishEvent(new Returned(id)); }
    }
    //#region listeners
    public static class Plain {                     // 커밋 뒤에 듣기만
        final JdbcTemplate db; public Plain(JdbcTemplate db) { this.db = db; }
        @TransactionalEventListener
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public void on(Returned e) { pay(db, e.rentalId()); }
    }
    public static class Logged {                    // Modulith가 발행을 적어 둠
        final JdbcTemplate db; public Logged(JdbcTemplate db) { this.db = db; }
        @ApplicationModuleListener
        public void on(Returned e) { pay(db, e.rentalId()); }
    }
    //#endregion
    //#region relay
    /** 보낼 일을 우리가 적고, 우리가 다시 봐요. */
    static void relay(JdbcTemplate db) {
        var left = "SELECT id FROM todo WHERE NOT sent";
        for (String id : db.queryForList(left, String.class)) {
            pay(db, id);
            db.update("UPDATE todo SET sent = true WHERE id = ?", id);
        }
    }
    //#endregion
    @Bean Returns returns(JdbcTemplate db, ApplicationEventPublisher events, org.springframework.core.env.Environment env) { return new Returns(db, events, env.matchesProfiles("outbox")); }
    @Bean @Profile("plain") Plain plain(JdbcTemplate db) { return new Plain(db); }
    @Bean @Profile("logged") Logged logged(JdbcTemplate db) { return new Logged(db); }

    /** 방법, 할 일(close 또는 restart), 다시 보내기 설정. */
    public static void main(String[] args) {
        die = args[1].equals("close");
        var app = new SpringApplicationBuilder(Child.class).web(WebApplicationType.NONE).profiles(args[0]).properties("spring.main.banner-mode=off", "logging.level.root=" + System.getProperty("log", "off"), "spring.datasource.url=" + System.getenv("PG_URL"),
                "spring.modulith.events.jdbc.schema-initialization.enabled=true",
                "spring.autoconfigure.exclude=" + (args[0].equals("logged") ? "" : "org.springframework.modulith.events.config.EventPublicationAutoConfiguration,org.springframework.modulith.events.jdbc.JdbcEventPublicationAutoConfiguration"), "spring.modulith.events.republish-outstanding-events-on-restart=" + args[2]);
        try (var c = app.run()) {
            var db = c.getBean(JdbcTemplate.class);
            if (die) c.getBean(Returns.class).close("R1");
            if (args[0].equals("outbox") && (die || args[2].equals("true"))) relay(db);
            for (int i = 0; i < 30 && db.queryForObject("SELECT count(*) FROM ledger", Integer.class) == 0; i++) Thread.sleep(50);
        } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }
    static final List<String> MODES = List.of("plain", "logged", "outbox");
}
