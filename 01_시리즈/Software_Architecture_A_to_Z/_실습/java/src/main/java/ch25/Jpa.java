package ch25;

import static kit.Kit.*;

import jakarta.persistence.*;
import java.util.function.Function;
import org.hibernate.SessionFactory;
import org.hibernate.jpa.HibernatePersistenceConfiguration;

/** Hibernate 하나를 H2 위에 켜요. */
final class Jpa {
    static SessionFactory open(String name, Class<?>... entities) {
        java.util.logging.LogManager.getLogManager().reset(); ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("ROOT")).setLevel(ch.qos.logback.classic.Level.OFF);
        try (var db = h2(name)) {
            sql(db, "CREATE TABLE bike(id VARCHAR(9) PRIMARY KEY, lockSecret VARCHAR(20))", "CREATE TABLE rental(id VARCHAR(9) PRIMARY KEY, riderName VARCHAR(20), closedAt TIMESTAMP(3) WITH TIME ZONE, staffMemo VARCHAR(40), bike_id VARCHAR(9))",
                    "INSERT INTO bike VALUES('B17', 'k-9f31')", "INSERT INTO rental VALUES('R1', '김하늘', '2026-03-31 14:59:59.999+00', '연체 두 번', 'B17')");
        } catch (java.sql.SQLException e) { throw new IllegalStateException(e); }
        return new HibernatePersistenceConfiguration(name).managedClasses(entities).jdbcUrl("jdbc:h2:mem:" + name + ";DB_CLOSE_DELAY=-1").jdbcUsername("").jdbcPassword("").property("hibernate.generate_statistics", "true").createEntityManagerFactory();
    }
    /** 트랜잭션 안에서 일하고 커밋해요. */
    static <T> T tx(SessionFactory f, Function<EntityManager, T> work) { return f.callInTransaction(work::apply); }
}
