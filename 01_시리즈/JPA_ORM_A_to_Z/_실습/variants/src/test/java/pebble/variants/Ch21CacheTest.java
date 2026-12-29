package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import jakarta.persistence.Cacheable;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.annotations.Cache;
import org.hibernate.annotations.CacheConcurrencyStrategy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 21장. 2차 캐시가 있으면 추가 쿼리는 어떻게 달라질까? */
class Ch21CacheTest {

    // #region cached
    @Entity(name = "Stop") @Cacheable @Cache(usage = CacheConcurrencyStrategy.READ_WRITE)
    static class Stop {   // 자주 읽고 거의 안 바뀌는 대여소
        @Id Long id; String name;
        Stop() {} Stop(Long id, String name) { this.id = id; this.name = name; }
        String getName() { return name; }
    }
    // #endregion

    @Entity(name = "Hire") static class Hire {
        @Id Long id; @ManyToOne(fetch = FetchType.LAZY) Stop stop;
        Hire() {} Hire(Long id, Stop stop) { this.id = id; this.stop = stop; }
    }

    @Test @DisplayName("2차 캐시는 컨텍스트가 끝나도 남아서 두 번째 요청의 대여소 조회를 없앤다")
    void secondLevel() {
        Observation log = Observation.start("21-second-level");
        // #region settings
        var settings = Map.of(
                "hibernate.cache.use_second_level_cache", "true",
                "hibernate.cache.region.factory_class", "jcache",
                "hibernate.javax.cache.missing_cache_strategy", "create");
        // #endregion
        try (Variant v = Variant.of(settings, Stop.class, Hire.class)) {
            v.run(em -> {
                Stop a = new Stop(1L, "가람역"), b = new Stop(2L, "도서관");
                em.persist(a); em.persist(b);
                for (long i = 1; i <= 4; i++) em.persist(new Hire(i, i % 2 == 0 ? a : b));
            });
            v.emf.getCache().evictAll();                            // 저장하면서 들어간 값을 비우고 시작해요
            for (int request = 1; request <= 2; request++) {
                SqlTrace.clear();
                v.run(em -> em.createQuery("select h from Hire h", Hire.class).getResultList().forEach(h -> h.stop.getName()));
                long hire = SqlTrace.events().stream().filter(e -> e.kind.equals("select") && e.sql.contains("from Hire")).count();
                log.line("%d번째 요청: 목록 %d번 + 대여소 %d번", request, hire, SqlTrace.count("select") - hire);
            }
            assertThat(SqlTrace.count("select")).isEqualTo(1);
            SqlTrace.verify(() -> v.jdbc.update("update Stop set name = '중앙역' where id = 1"));           // 다른 프로그램이 직접 고쳤어요
            String cached = v.call(em -> em.find(Stop.class, 1L).getName());
            log.line("다른 프로그램이 DB에서 '중앙역'으로 바꾼 뒤 읽은 이름: %s", cached);
        }
        log.save();
    }
}
