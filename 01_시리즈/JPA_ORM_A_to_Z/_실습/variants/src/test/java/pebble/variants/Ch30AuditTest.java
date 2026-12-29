package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Optional;

import javax.sql.DataSource;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import pebble.lab.JdbcSpy;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;

/** 30장. 누가 언제 만들고 고쳤는지 적어 두기. */
class Ch30AuditTest {

    static String currentRider = "U1";
    static Instant now = Instant.parse("2026-05-18T00:00:00Z");

    // #region audited
    @MappedSuperclass
    @EntityListeners(AuditingEntityListener.class)   // 저장 직전에 아래 칸을 채워 줘요
    abstract static class Audited {
        @CreatedDate @Column(updatable = false) Instant createdAt;
        @CreatedBy @Column(updatable = false, length = 24) String createdBy;
        @LastModifiedDate Instant updatedAt;
        @LastModifiedBy @Column(length = 24) String updatedBy;
    }

    @Entity(name = "Guide") static class Guide extends Audited {
        @Id Long id;
        String text;
        @Version Integer version;   // 새 객체인지 알려 주는 역할도 해요(5장)
        Guide() {}
        Guide(Long id, String text) { this.id = id; this.text = text; }
    }
    // #endregion

    // #region config
    @Configuration @EnableJpaAuditing(auditorAwareRef = "auditor", dateTimeProviderRef = "clock")
    static class Config {
        @Bean AuditorAware<String> auditor() { return () -> Optional.of(currentRider); }          // 실제 앱에서는 로그인한 사용자예요
        @Bean DateTimeProvider clock() { return () -> Optional.of(now); }                         // 시험에서 시각을 고정하려고 둬요
        // #endregion

        @Bean DataSource dataSource() { return JdbcSpy.wrap(Variant.pool()); }
        @Bean LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
            var bean = new LocalContainerEntityManagerFactoryBean();
            bean.setDataSource(dataSource);
            bean.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            bean.setManagedTypes(org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes.of(Guide.class.getName(), Audited.class.getName()));
            bean.getJpaPropertyMap().put("hibernate.hbm2ddl.auto", "create-drop");
            bean.getJpaPropertyMap().put("hibernate.jdbc.time_zone", "UTC");
            return bean;
        }
        @Bean JpaTransactionManager transactionManager(EntityManagerFactory emf) { return new JpaTransactionManager(emf); }
    }

    @Test @DisplayName("만든 사람과 고친 사람이 저장할 때 채워진다")
    void auditing() {
        Observation log = Observation.start("30-audit");
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            var tx = new TransactionTemplate(context.getBean(JpaTransactionManager.class));
            currentRider = "U1";
            now = Instant.parse("2026-05-18T00:00:00Z");
            tx.executeWithoutResult(s -> em.persist(new Guide(1L, "헬멧을 쓰세요")));
            print(log, "U1이 만듦      ", tx.execute(s -> em.find(Guide.class, 1L)));
            currentRider = "U2";
            now = Instant.parse("2026-05-19T00:00:00Z");
            tx.executeWithoutResult(s -> em.find(Guide.class, 1L).text = "헬멧을 꼭 쓰세요");
            print(log, "U2가 고침      ", tx.execute(s -> em.find(Guide.class, 1L)));
            currentRider = "U3";
            now = Instant.parse("2026-05-20T00:00:00Z");
            tx.executeWithoutResult(s -> em.find(Guide.class, 1L).text = "헬멧을 꼭 쓰세요");       // 같은 글이에요
            print(log, "U3이 같은 값   ", tx.execute(s -> em.find(Guide.class, 1L)));
            SqlTrace.clear();
            tx.executeWithoutResult(s -> em.createQuery("update Guide g set g.text = '벌크'").executeUpdate());
            print(log, "U3이 벌크로    ", tx.execute(s -> em.find(Guide.class, 1L)));
            assertThat(log.text()).contains("고친 사람 U2");
        }
        log.save();
    }

    private static void print(Observation log, String when, Guide g) {
        log.line("%s 만든 사람 %s %s, 고친 사람 %s %s, 버전 %d, 글 '%s'", when, g.createdBy, g.createdAt.toString().substring(0, 10), g.updatedBy, g.updatedAt.toString().substring(0, 10), g.version, g.text);
    }
}
