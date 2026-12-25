package ch26;

import com.zaxxer.hikari.*;
import javax.sql.DataSource;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/** 스프링의 선언적 트랜잭션을 H2 하나 위에 켜요. 연결 수는 -Dpool=숫자. */
@Configuration @EnableTransactionManagement
class Lab {
    static AnnotationConfigApplicationContext open(int pool, Class<?>... beans) {
        ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("ROOT")).setLevel(ch.qos.logback.classic.Level.OFF);
        System.setProperty("pool", "" + pool);
        var c = new AnnotationConfigApplicationContext(); c.register(Lab.class); if (beans.length > 0) c.register(beans); c.refresh(); return c;
    }
    @Bean HikariDataSource db() {
        var h = new HikariConfig(); h.setJdbcUrl("jdbc:h2:mem:ch26-" + System.nanoTime() + ";DB_CLOSE_DELAY=-1"); h.setMaximumPoolSize(Integer.getInteger("pool")); h.setConnectionTimeout(1000);
        var ds = new HikariDataSource(h); new JdbcTemplate(ds).execute("CREATE TABLE note(who VARCHAR(20))"); return ds;
    }
    @Bean JdbcTemplate sql(DataSource db) { return new JdbcTemplate(db); }
    @Bean PlatformTransactionManager tx(DataSource db) { return new DataSourceTransactionManager(db); }

    static int left(JdbcTemplate db) { int n = db.queryForObject("SELECT COUNT(*) FROM note", Integer.class); db.update("DELETE FROM note"); return n; }
}
