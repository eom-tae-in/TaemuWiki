package pebble.lab;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceConfiguration;
import jakarta.persistence.ValidationMode;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Spring 없이 Hibernate만 띄우는 작은 실험대예요. 실험마다 자기 엔티티 클래스만 등록해서,
 * 같은 이름의 엔티티나 일부러 틀리게 만든 매핑이 다른 실험과 섞이지 않아요.
 * 표는 Hibernate가 만들고(create-drop) 실험이 끝나면 지워요.
 */
public final class Variant implements AutoCloseable {

    private static HikariDataSource pool;

    public final EntityManagerFactory emf;
    public final DataSource dataSource;
    public final JdbcTemplate jdbc;

    private Variant(EntityManagerFactory emf, DataSource dataSource) {
        this.emf = emf;
        this.dataSource = dataSource;
        this.jdbc = new JdbcTemplate(dataSource);
    }

    public static Variant of(Class<?>... entities) { return of(Map.of(), entities); }

    public static Variant of(Map<String, ?> settings, Class<?>... entities) {
        DataSource spied = JdbcSpy.wrap(pool());
        Map<String, Object> all = new HashMap<>();
        all.put("jakarta.persistence.nonJtaDataSource", spied);
        if (!settings.containsKey("jakarta.persistence.schema-generation.database.action")) {
            all.put("hibernate.hbm2ddl.auto", "create-drop");     // 만들고, 닫을 때 지워서 다음 실험에 남기지 않아요
        }
        all.put("hibernate.jdbc.time_zone", "UTC");
        all.put("hibernate.generate_statistics", "true");
        all.putAll(settings);
        // Jakarta Persistence 3.2부터 persistence.xml 없이 코드로 설정할 수 있어요
        PersistenceConfiguration config = new PersistenceConfiguration("variant");
        config.validationMode(ValidationMode.NONE);               // 8장에서만 켜서 비교해요
        List.of(entities).forEach(config::managedClass);
        all.forEach(config::property);
        if (settings.get("jakarta.persistence.validation.mode") instanceof String mode) {
            config.validationMode(ValidationMode.valueOf(mode.toUpperCase()));
        }
        return new Variant(config.createEntityManagerFactory(), spied);
    }

    public static synchronized HikariDataSource pool() {
        if (pool == null) {
            LabDb.Target t = LabDb.target("pebble_variants");
            HikariConfig c = new HikariConfig();
            c.setJdbcUrl(t.url());
            c.setUsername(t.user());
            c.setPassword(t.password());
            c.setMaximumPoolSize(8);
            pool = new HikariDataSource(c);
        }
        return pool;
    }

    /** 새 EntityManager와 새 트랜잭션에서 실행하고 커밋해요. 예외가 나면 롤백해요. */
    public void run(Consumer<EntityManager> work) { call(em -> { work.accept(em); return null; }); }

    public <T> T call(Function<EntityManager, T> work) {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            try {
                T result = work.apply(em);
                em.getTransaction().commit();
                return result;
            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) em.getTransaction().rollback();
                throw e;
            }
        }
    }

    /** 검증용 조회. 업무 SQL 집계에서 빠져요. */
    public <T> T check(Class<T> type, String sql, Object... args) {
        return SqlTrace.verify(() -> jdbc.queryForObject(sql, type, args));
    }

    public List<Map<String, Object>> rows(String sql, Object... args) {
        return SqlTrace.verify(() -> jdbc.queryForList(sql, args));
    }

    @Override public void close() { emf.close(); }
}
