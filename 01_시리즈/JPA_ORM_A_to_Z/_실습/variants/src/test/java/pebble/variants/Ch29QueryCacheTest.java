package pebble.variants;

import java.util.Map;

import jakarta.persistence.Cacheable;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Id;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.annotations.Cache;
import org.hibernate.annotations.CacheConcurrencyStrategy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 29장. 1차, 2차, 쿼리 캐시가 각각 무엇을 기억하나. */
class Ch29QueryCacheTest {

    // #region cached-entity
    @Entity(name = "Zone") @Cacheable @Cache(usage = CacheConcurrencyStrategy.READ_WRITE)
    static class Zone { @Id Long id; String name; Zone() {} Zone(Long id, String name) { this.id = id; this.name = name; } }
    // #endregion

    private static void byName(EntityManager em) {
        // #region query-cache
        em.createQuery("select z from Zone z where z.name = '도심'", Zone.class)
                // 이 쿼리의 결과를 기억해 줘
                .setHint("org.hibernate.cacheable", true).getResultList();
        // #endregion
    }

    @Test @DisplayName("캐시마다 막아 주는 조회가 다르다")
    void layers() {
        Observation log = Observation.start("29-caches");
        try (Variant v = Variant.of(Map.of("hibernate.cache.use_second_level_cache", true, "hibernate.cache.use_query_cache", true,
                "hibernate.cache.region.factory_class", "jcache", "hibernate.javax.cache.missing_cache_strategy", "create"), Zone.class)) {
            v.run(em -> { em.persist(new Zone(1L, "도심")); em.persist(new Zone(2L, "강변")); });
            v.emf.getCache().evictAll();
            step(log, "같은 트랜잭션에서 find 두 번", () -> v.run(em -> { em.find(Zone.class, 1L); em.find(Zone.class, 1L); }));
            step(log, "새 트랜잭션에서 find", () -> v.run(em -> em.find(Zone.class, 1L)));
            step(log, "조건 조회 (쿼리 캐시를 켬)", () -> v.run(Ch29QueryCacheTest::byName));
            step(log, "새 트랜잭션에서 같은 조건 조회", () -> v.run(Ch29QueryCacheTest::byName));
            step(log, "강변의 이름을 엔티티로 바꿈", () -> v.run(em -> em.find(Zone.class, 2L).name = "강변공원"));
            step(log, "다시 같은 조건 조회", () -> v.run(Ch29QueryCacheTest::byName));
            v.rows("select 1");
            v.jdbc.update("update Zone set name = '도심' where id = 2");          // Hibernate를 거치지 않고 바꿨어요
            SqlTrace.clear();
            int[] found = new int[1];
            step(log, "JDBC로 바꾼 뒤 같은 조건 조회", () -> v.run(em -> found[0] = em.createQuery("select z from Zone z where z.name = '도심'", Zone.class).setHint("org.hibernate.cacheable", true).getResultList().size()));
            log.line("  DB에는 도심이 2곳, 받은 결과는 %d곳", found[0]);
        }
        log.save();
    }

    private static void step(Observation log, String name, Runnable work) {
        SqlTrace.clear();
        work.run();
        log.line("%s: SELECT %d번", name, SqlTrace.count("select"));
    }
}
