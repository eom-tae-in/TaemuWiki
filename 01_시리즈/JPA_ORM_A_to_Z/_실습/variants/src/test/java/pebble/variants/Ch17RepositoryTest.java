package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.NamedQuery;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.JpaSort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

/** 17장. Spring Data JPA가 메서드 이름에서 만드는 쿼리는? (실패하는 시점과 예약된 이름) */
class Ch17RepositoryTest {

    // #region named
    @Entity(name = "Stop")
    @NamedQuery(name = "Stop.inCity",
            query = "select s from Stop s where s.city = ?1 order by s.id")
    static class Stop {
    // #endregion
        @Id Long id;
        String city;
        String name;
        Stop() {}
        Stop(Long id, String city, String name) { this.id = id; this.city = city; this.name = name; }
        public Long getId() { return id; }
        public String getCity() { return city; }
        public String getName() { return name; }
    }

    // #region repository
    interface Stops extends JpaRepository<Stop, Long> {
        List<Stop> inCity(String city);   // 이름이 같은 명명 쿼리를 써요

        Stop findByName(String name);                                     // 0건이면 null
        Optional<Stop> findOneByName(String name);   // 0건이면 빈 Optional

        long deleteByCity(String city);   // 읽어서 한 건씩 지워요

        @Query("select s from Stop s where s.city = ?1")
        List<Stop> sortedIn(String city, Sort sort);
    }
    // #endregion

    interface TypoInName extends JpaRepository<Stop, Long> { List<Stop> findByCitty(String city); }
    interface TypoInJpql extends JpaRepository<Stop, Long> { @Query("select s from Stop s where s.citty = ?1") List<Stop> bad(String city); }
    interface TypoInSql extends JpaRepository<Stop, Long> { @Query(value = "select * from Stop where citty = ?1", nativeQuery = true) List<Stop> bad(String city); }

    @Test @DisplayName("오타가 드러나는 시점은 방법마다 다르다")
    void whenTyposFail() {
        Observation log = Observation.start("17-typos");
        try (Variant v = Variant.of(Stop.class)) {
            start(v, log, "메서드 이름의 오타", TypoInName.class, r -> r.findByCitty("가람"));
            start(v, log, "JPQL의 오타       ", TypoInJpql.class, r -> r.bad("가람"));
            start(v, log, "네이티브 SQL의 오타", TypoInSql.class, r -> r.bad("가람"));
        }
        log.save();
    }

    private static <R> void start(Variant v, Observation log, String name, Class<R> type, Consumer<R> call) {
        try {
            v.run(em -> {
                R repo;
                try { repo = new JpaRepositoryFactory(em).getRepository(type); }
                catch (RuntimeException e) { log.line("%s: 저장소를 만들 때 실패 (%s)", name, root(e)); return; }
                try { call.accept(repo); }
                catch (RuntimeException e) { log.line("%s: 메서드를 부를 때 실패 (%s)", name, root(e)); }
            });
        } catch (RuntimeException rollback) { /* 실패한 트랜잭션이라 롤백돼요 */ }
    }

    private static String root(Throwable e) {
        String m = String.valueOf(NestedExceptionUtils.getMostSpecificCause(e).getMessage()).lines().findFirst().orElse("");
        return m.replaceAll("pebble[.\\w]*[$]", "").replaceAll(" \\[.*", "");
    }

    @Test @DisplayName("명명 쿼리, 0건과 여러 건, deleteBy, 정렬")
    void behaviours() {
        Observation log = Observation.start("17-behaviours");
        try (Variant v = Variant.of(Stop.class)) {
            v.run(em -> { em.persist(new Stop(1L, "가람", "정문")); em.persist(new Stop(2L, "가람", "도서관")); em.persist(new Stop(3L, "강변", "정문")); });
            v.run(em -> {
                Stops stops = new JpaRepositoryFactory(em).getRepository(Stops.class);
                log.line("명명 쿼리 inCity: %s", stops.inCity("가람").stream().map(Stop::getName).toList());
                log.line("0건: findByName = %s, findOneByName = %s", stops.findByName("없음"), stops.findOneByName("없음"));
                try { stops.findByName("정문"); }
                catch (RuntimeException e) { log.line("2건: %s", e.getClass().getSimpleName()); }
            });
            v.run(em -> {
                Stops stops = new JpaRepositoryFactory(em).getRepository(Stops.class);
                // #region sort
                stops.sortedIn("가람", Sort.by("name"));   // 속성 이름은 확인해 줘요
                try { stops.sortedIn("가람", Sort.by("length(name)")); }
                catch (RuntimeException e) {
                    log.line("정렬에 함수를 넣으면: %s", e.getClass().getSimpleName());
                }
                // 위험을 알고 허용
                List<Stop> byLength = stops.sortedIn("가람",
                        JpaSort.unsafe("length(name)"));
                // #endregion
                log.line("JpaSort.unsafe로 허용: %s", byLength.stream().map(Stop::getName).toList());
            });
            SqlTrace.clear();
            long deleted = v.call(em -> new JpaRepositoryFactory(em).getRepository(Stops.class).deleteByCity("가람"));
            log.line("").line("deleteByCity가 지운 수: %d", deleted).sql();
        }
        log.save();
    }
}
