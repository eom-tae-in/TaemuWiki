package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.TenantId;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 30장. 논리 삭제, 유일성, 지역 격리, 보존 기간. */
class Ch30SoftDeleteTest {

    // #region soft-delete
    @Entity(name = "Coupon") @SoftDelete   // deleted 열을 만들고 관리해 줘요
    @Table(uniqueConstraints = @UniqueConstraint(name = "uk_coupon_code",
            columnNames = "code"))
    static class Coupon {
        @Id Long id;
        @Column(length = 20) String code;
        Coupon() {}
        Coupon(Long id, String code) { this.id = id; this.code = code; }
    }
    // #endregion

    @Test @DisplayName("지운 행은 조회에서 사라지지만 표와 유일 제약에는 남아 있다")
    void softDelete() {
        Observation log = Observation.start("30-soft-delete");
        try (Variant v = Variant.of(Coupon.class)) {
            v.run(em -> em.persist(new Coupon(1L, "WELCOME")));
            SqlTrace.clear();
            // #region remove
            v.run(em -> em.remove(em.find(Coupon.class, 1L)));
            long visible = v.call(em -> em.createQuery("select count(c) from Coupon c", Long.class).getSingleResult());
            // #endregion
            log.sql().line("JPQL로 센 쿠폰 %d개, 표의 행 %d개", visible, v.check(Integer.class, "select count(*) from Coupon"));
            try { v.run(em -> em.persist(new Coupon(2L, "WELCOME"))); log.line("같은 코드로 다시 만들기: 성공"); }
            catch (RuntimeException e) { log.line("같은 코드로 다시 만들기: %s", Ch08EntityTest.root(e).replaceAll(":.*", "")); }

            // 살아 있는 행끼리만 겹치지 않게 바꿔요
            // #region active-unique
            if (LabDb.isMySql()) {
                v.jdbc.execute("alter table Coupon drop index uk_coupon_code");
                v.jdbc.execute("alter table Coupon add column active_code varchar(20) generated always as (if(deleted, null, code))");
                // NULL끼리는 겹쳐도 돼요
                v.jdbc.execute("create unique index uk_coupon_active "
                        + "on Coupon (active_code)");
            } else {
                v.jdbc.execute("alter table Coupon drop constraint uk_coupon_code");
                v.jdbc.execute("create unique index uk_coupon_active on Coupon (code) "
                        + "where not deleted");
            }
            // #endregion
            v.run(em -> em.persist(new Coupon(2L, "WELCOME")));
            log.line("제약을 바꾼 뒤 다시 만들기: 성공");
            try { v.run(em -> em.persist(new Coupon(3L, "WELCOME"))); log.line("살아 있는 코드와 겹치기: 성공"); }
            catch (RuntimeException e) { log.line("살아 있는 코드와 겹치기: %s", Ch08EntityTest.root(e).replaceAll(":.*", "")); }
        }
        log.save();
    }

    @Entity(name = "Usage") @Table(name = "coupon_usage") static class Usage { @Id Long id; @ManyToOne(fetch = FetchType.LAZY) Coupon coupon; }

    @Test @DisplayName("논리 삭제 엔티티를 가리키는 LAZY 연관은 만들 수 없다")
    void lazyToSoftDeleted() {
        Observation log = Observation.start("30-soft-delete-lazy");
        try { Variant.of(Coupon.class, Usage.class).close(); log.line("통과"); }
        catch (RuntimeException e) { log.line("%s", Ch08EntityTest.root(e).replaceAll("pebble[.\\w]*[$]", "")); }
        log.save();
    }

    // #region tenant
    @Entity(name = "Dock") static class Dock {
        @Id Long id;
        @TenantId String tenantId;   // Hibernate가 채우고, 조건으로도 붙여요
        String name;
        Dock() {}
        Dock(Long id, String name) { this.id = id; this.name = name; }
    }
    // #endregion

    @Test @DisplayName("TenantId는 엔티티 조회를 막아 주지만 네이티브 SQL은 막지 못한다")
    void tenant() {
        Observation log = Observation.start("30-tenant");
        String[] now = {"A"};
        CurrentTenantIdentifierResolver<String> resolver = new CurrentTenantIdentifierResolver<>() {
            @Override public String resolveCurrentTenantIdentifier() { return now[0]; }
            @Override public boolean validateExistingCurrentSessions() { return false; }
        };
        try (Variant v = Variant.of(Map.of("hibernate.tenant_identifier_resolver", resolver), Dock.class)) {
            v.run(em -> em.persist(new Dock(1L, "가람역")));
            now[0] = "B";
            v.run(em -> em.persist(new Dock(2L, "강변")));
            SqlTrace.clear();
            v.run(em -> {
                log.line("B로 접속: find(A의 1번) = %s", em.find(Dock.class, 1L));
                log.line("B로 접속: JPQL %s", em.createQuery("select d.name from Dock d", String.class).getResultList());
                log.line("B로 접속: 네이티브 %s", em.createNativeQuery("select name from Dock order by id", String.class).getResultList());
            });
            log.sql();
        }
        log.save();
    }

    // #region old-log
    @Entity(name = "AccessLog") static class AccessLog { @Id Long id; LocalDate day; AccessLog() {} AccessLog(Long id, LocalDate day) { this.id = id; this.day = day; } }
    // #endregion

    @Test @DisplayName("보존 기간이 지난 행은 조금씩 나눠 지운다")
    void retention() {
        Observation log = Observation.start("30-retention");
        try (Variant v = Variant.of(Map.of("hibernate.jdbc.batch_size", 500), AccessLog.class)) {
            v.run(em -> { for (long i = 1; i <= 3_000; i++) em.persist(new AccessLog(i, i <= 2_500 ? LocalDate.of(2025, 1, 1) : LocalDate.of(2026, 5, 1))); });
            SqlTrace.clear();
            // #region retention
            LocalDate keepFrom = LocalDate.of(2026, 1, 1);
            int deleted;
            do {
                deleted = v.call(em -> {
                    List<Long> ids = em.createQuery("select a.id from AccessLog a "
                            + "where a.day < :keepFrom order by a.id", Long.class)
                            .setParameter("keepFrom", keepFrom).setMaxResults(1_000)
                            .getResultList();
                    return ids.isEmpty() ? 0
                            : em.createQuery("delete from AccessLog a "
                                    + "where a.id in :ids").setParameter("ids", ids)
                                    .executeUpdate();
                });   // 1,000건마다 커밋해서 잠금을 짧게 쥐어요
                log.line("지운 행 %d", deleted);
            } while (deleted > 0);
            // #endregion
            log.line("커밋 %d번, 남은 행 %d", SqlTrace.count("commit"), v.check(Integer.class, "select count(*) from AccessLog"));
            assertThat(v.check(Integer.class, "select count(*) from AccessLog")).isEqualTo(500);
        }
        log.save();
    }
}
