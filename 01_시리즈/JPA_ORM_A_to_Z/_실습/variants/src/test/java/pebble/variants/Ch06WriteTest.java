package pebble.variants;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.annotations.DynamicUpdate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 06장. 언제, 어떤 순서로, 어떤 열이 SQL에 들어갈까? */
class Ch06WriteTest {

    @Entity(name = "Notice") static class Notice {
        @Id Long id;
        String title;
        String body;
    }

    @Entity(name = "DynamicNotice") @DynamicUpdate static class DynamicNotice {
        @Id Long id;
        String title;
        String body;
    }

    @Test @DisplayName("기본 UPDATE는 모든 열을, @DynamicUpdate는 바뀐 열만 적는다")
    void columns() {
        Observation log = Observation.start("06-columns");
        try (Variant v = Variant.of(Notice.class, DynamicNotice.class)) {
            v.run(em -> {
                Notice n = new Notice(); n.id = 1L; n.title = "점검"; n.body = "새벽 2시"; em.persist(n);
                DynamicNotice d = new DynamicNotice(); d.id = 1L; d.title = "점검"; d.body = "새벽 2시"; em.persist(d);
            });
            SqlTrace.clear();
            v.run(em -> em.find(Notice.class, 1L).title = "점검 안내");
            v.run(em -> em.find(DynamicNotice.class, 1L).title = "점검 안내");
            SqlTrace.events().stream().filter(e -> e.kind.equals("update")).forEach(e -> log.line("%s", e));
        }
        log.save();
    }

    @Entity(name = "IdentityMemo") static class IdentityMemo {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    }

    @Entity(name = "AssignedMemo6") static class AssignedMemo {
        @Id Long id;
    }

    @Test @DisplayName("IDENTITY는 persist하는 순간 INSERT가 나간다")
    void identityInsertsImmediately() {
        Observation log = Observation.start("06-identity");
        try (Variant v = Variant.of(IdentityMemo.class, AssignedMemo.class)) {
            // #region identity
            SqlTrace.clear();
            v.run(em -> {
                AssignedMemo assigned = new AssignedMemo();
                assigned.id = 1L;
                em.persist(assigned);
                log.line("직접 정한 키: persist 직후 INSERT %d번",
                        SqlTrace.count("insert"));
                SqlTrace.clear();

                IdentityMemo identity = new IdentityMemo();
                em.persist(identity);
                log.line("IDENTITY:    persist 직후 INSERT %d번, 받은 id = %d",
                        SqlTrace.count("insert"), identity.id);
            });
            // #endregion
            log.line("").line("IDENTITY를 persist한 뒤의 SQL").sql();
        }
        log.save();
    }

    @Entity(name = "Locker") static class Locker {
        @Id Long id;
        @Column(unique = true) String code;
        Locker() {}
        Locker(Long id, String code) { this.id = id; this.code = code; }
    }

    @Test @DisplayName("지우고 넣어도 flush에서는 INSERT가 먼저 나간다")
    void actionOrder() {
        Observation log = Observation.start("06-order");
        try (Variant v = Variant.of(Locker.class)) {
            v.run(em -> em.persist(new Locker(1L, "A-1")));
            // #region order
            assertThatThrownBy(() -> v.run(em -> {
                em.remove(em.find(Locker.class, 1L));     // 1번 보관함을 지우고
                em.persist(new Locker(2L, "A-1"));   // 같은 코드로 새 보관함을 만들어요
            })).satisfies(e -> log.line("그냥 커밋: %s", e.getClass().getSimpleName()));
            // #endregion
            SqlTrace.clear();
            // #region order-fixed
            v.run(em -> {
                em.remove(em.find(Locker.class, 1L));
                em.flush();                               // DELETE를 먼저 내보내요
                em.persist(new Locker(2L, "A-1"));
            });
            // #endregion
            log.line("중간에 flush: 성공").sql();
        }
        log.save();
    }

    @Test @DisplayName("실패한 쪽의 SQL 순서를 따로 남긴다")
    void actionOrderSql() {
        Observation log = Observation.start("06-order-failed");
        try (Variant v = Variant.of(Locker.class)) {
            v.run(em -> em.persist(new Locker(1L, "A-1")));
            SqlTrace.clear();
            assertThatThrownBy(() -> v.run(em -> {
                em.remove(em.find(Locker.class, 1L));
                em.persist(new Locker(2L, "A-1"));
            }));
            log.sql();
        }
        log.save();
    }
}
