package ch30;

import static lab.Lab.*;
import static org.springframework.transaction.support.TransactionSynchronizationManager.hasResource;

import java.util.*;
import javax.sql.DataSource;
import lab.Pg;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.kafka.core.*;
import org.springframework.transaction.TransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** @Transactional 안에서 실제로 열린 것이 DB 트랜잭션인지 Kafka 트랜잭션인지 물어봐요. */
public class WhichManager {
    // #region service
    static class Service {
        final DataSource db; final ProducerFactory<?, ?> kafka;
        Service(DataSource db, ProducerFactory<?, ?> kafka) {
            this.db = db; this.kafka = kafka;
        }

        /** 지금 스레드에 묶인 자원을 봐요. 이름이 아니라 실제로 열린 것을 물어요. */
        String open() {
            var out = new ArrayList<String>();
            if (hasResource(db)) out.add("DB");      // 스프링이 묶어 둔 것이 있나
            if (hasResource(kafka)) out.add("Kafka");
            return out.isEmpty() ? "열린 트랜잭션 없음" : String.join(" + ", out);
        }

        public String none() { return open(); }
        @Transactional public String plain() { return open(); }
        public String self() { return plain(); }                 // 내 메서드를 직접 불러요
        @Transactional("transactionManager") public String db() { return open(); }
        @Transactional("kafkaTransactionManager")
        public String kafka() { return open(); }

        @Transactional public void writeThenFail(JdbcTemplate jdbc) {
            jdbc.update("INSERT INTO note VALUES ('지워져야 하는 줄')");
            throw new IllegalStateException("업무 오류");
        }
    }
    // #endregion

    @EnableAutoConfiguration @Import(Service.class)
    static class App {}

    // #region both
    static class Both extends App {
        @Bean @Primary JdbcTransactionManager transactionManager(DataSource db) {
            return new JdbcTransactionManager(db);       // 이름 없는 @Transactional은 DB로
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String prefix = "--spring.kafka.producer.transaction-id-prefix=moduta-1-";
        show("transaction-id-prefix 없음", App.class);
        show("transaction-id-prefix 있음", App.class, prefix);
        show("transaction-id-prefix 있음 + DB 관리자를 직접 만듦", Both.class, prefix);
    }

    static void show(String what, Class<?> config, String... settings) throws Exception {
        try (var pg = new Pg("which")) {
            pg.run("CREATE TABLE note (body text)");
            var all = new ArrayList<>(List.of("--spring.datasource.url=" + Pg.URL + "&currentSchema=" + pg.schema)); all.addAll(List.of(settings));
            say("[%s]", what);
            try (var app = new SpringApplicationBuilder(config).run(all.toArray(String[]::new))) {
                say("  관리자 빈: %s", String.join(", ", app.getBeanNamesForType(TransactionManager.class)));
                var s = app.getBean(Service.class);
                row("표시 없음", s::none);
                row("@Transactional", s::plain);
                row("같은 클래스 안에서 부름", s::self);
                row("@Transactional(\"transactionManager\")", s::db);
                row("@Transactional(\"kafkaTransactionManager\")", s::kafka);
                try { s.writeThenFail(app.getBean(JdbcTemplate.class)); } catch (IllegalStateException expected) { /* 일부러 */ }
                say("  DB에 쓰고 예외를 던진 뒤 남은 줄 %d개%n", pg.number("SELECT count(*) FROM note"));
            }
        }
    }
    interface Call { String get(); }
    static void row(String name, Call call) {
        String out; try { out = call.get(); } catch (Exception e) { out = e.getClass().getSimpleName(); }
        say("  %s%s", wide(name, 44), out);
    }
}
