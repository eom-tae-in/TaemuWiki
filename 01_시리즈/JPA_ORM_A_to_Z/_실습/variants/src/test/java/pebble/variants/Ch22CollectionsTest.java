package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.Hibernate;
import org.hibernate.Session;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 22장. 컬렉션 두 개를 한 번에 읽으면 생기는 일, 그래프의 두 가지 의미. */
class Ch22CollectionsTest {

    // #region two-bags
    @Entity(name = "Ride") static class Ride {
        @Id Long id;
        // 순서 열이 없는 List, 곧 bag이에요
        @OneToMany(mappedBy = "ride") List<Charge> charges = new ArrayList<>();
        @OneToMany(mappedBy = "ride") List<Photo> photos = new ArrayList<>();
        Ride() {}
        Ride(Long id) { this.id = id; }
    }
    // #endregion

    // #region bag-and-set
    @Entity(name = "SetRide") static class SetRide {
        @Id Long id;
        // bag
        @OneToMany(mappedBy = "ride") List<SetCharge> charges = new ArrayList<>();
        // 집합
        @OneToMany(mappedBy = "ride") Set<SetPhoto> photos = new LinkedHashSet<>();
        SetRide() {}
        SetRide(Long id) { this.id = id; }
    }
    // #endregion

    @Entity(name = "Charge") static class Charge { @Id Long id; @ManyToOne(fetch = FetchType.LAZY) Ride ride; Charge() {} Charge(Long id, Ride r) { this.id = id; ride = r; } }
    @Entity(name = "Photo") static class Photo { @Id Long id; @ManyToOne(fetch = FetchType.LAZY) Ride ride; Photo() {} Photo(Long id, Ride r) { this.id = id; ride = r; } }
    @Entity(name = "SetCharge") static class SetCharge { @Id Long id; @ManyToOne(fetch = FetchType.LAZY) SetRide ride; SetCharge() {} SetCharge(Long id, SetRide r) { this.id = id; ride = r; } }
    @Entity(name = "SetPhoto") static class SetPhoto { @Id Long id; @ManyToOne(fetch = FetchType.LAZY) SetRide ride; SetPhoto() {} SetPhoto(Long id, SetRide r) { this.id = id; ride = r; } }

    @Test @DisplayName("bag 두 개를 한 번에 fetch join하면 거절된다")
    void multipleBags() {
        Observation log = Observation.start("22-bags");
        try (Variant v = Variant.of(Ride.class, Charge.class, Photo.class)) {
            try {
                v.run(em -> em.createQuery("select r from Ride r left join fetch r.charges left join fetch r.photos", Ride.class).getResultList());
                log.line("통과");
            } catch (RuntimeException e) { log.line(Ch08EntityTest.root(e).replaceAll("pebble[.\\w]*[$]", "")); }
        }
        log.save();
    }

    @Test @DisplayName("한쪽을 Set으로 바꾸면 통과하지만 행은 곱해지고, bag에는 중복이 남는다")
    void cartesian() {
        Observation log = Observation.start("22-cartesian");
        try (Variant v = Variant.of(SetRide.class, SetCharge.class, SetPhoto.class)) {
            v.run(em -> {
                SetRide ride = new SetRide(1L);
                em.persist(ride);
                for (long i = 1; i <= 3; i++) em.persist(new SetCharge(i, ride));
                for (long i = 1; i <= 4; i++) em.persist(new SetPhoto(i, ride));
            });
            SqlTrace.clear();
            v.run(em -> {
                List<SetRide> rides = em.createQuery("select r from SetRide r left join fetch r.charges left join fetch r.photos", SetRide.class).getResultList();
                log.line("결제 3건, 사진 4장을 저장했어요");
                log.line("SQL이 읽은 행 %d, 대여 %d건, 결제 목록 %d개, 사진 집합 %d개",
                        SqlTrace.events().stream().filter(e -> e.kind.equals("select")).mapToInt(e -> e.rows).sum(),
                        rides.size(), rides.getFirst().charges.size(), rides.getFirst().photos.size());
            });
        }
        log.save();
    }

    @Test @DisplayName("대여 20건, 결제 20건씩, 사진 20장씩: 한 번에 읽기와 세 번에 나눠 읽기")
    void oneOrThree() {
        Observation log = Observation.start("22-one-or-three");
        try (Variant v = Variant.of(SetRide.class, SetCharge.class, SetPhoto.class)) {
            v.run(em -> {
                long c = 0, p = 0;
                for (long i = 1; i <= 20; i++) {
                    SetRide ride = new SetRide(i);
                    em.persist(ride);
                    for (int k = 0; k < 20; k++) { em.persist(new SetCharge(++c, ride)); em.persist(new SetPhoto(++p, ride)); }
                }
            });
            // #region one-or-three
            // #region one-query
            Read one = em ->
                    em.createQuery("select r from SetRide r left join fetch r.charges "
                            + "left join fetch r.photos", SetRide.class).getResultList();
            // #endregion
            Read three = em -> {
                em.unwrap(Session.class).setFetchBatchSize(100);
                List<SetRide> rides = em.createQuery("select r from SetRide r",
                        SetRide.class).getResultList();
                rides.forEach(r -> { r.charges.size(); r.photos.size(); });
                return rides;
            };
            // #endregion
            for (int warm = 0; warm < 30; warm++) { timed(v, one); timed(v, three); }
            report(log, "한 번에(fetch join 둘)", v, one);
            report(log, "나눠서(배치 100)      ", v, three);
        }
        log.save();
    }

    @Test @DisplayName("배치 로딩이 보내는 SQL: 남는 자리는 어떻게 채울까")
    void batchSql() {
        Observation log = Observation.start("22-batch-sql");
        try (Variant v = Variant.of(SetRide.class, SetCharge.class, SetPhoto.class)) {
            v.run(em -> { for (long i = 1; i <= 3; i++) { SetRide ride = new SetRide(i); em.persist(ride); em.persist(new SetCharge(i, ride)); } });
            SqlTrace.clear();
            v.run(em -> {
                em.unwrap(Session.class).setFetchBatchSize(5);
                em.createQuery("select r from SetRide r order by r.id", SetRide.class).getResultList().getFirst().charges.size();    // 하나만 열었어요
            });
            log.sql();
        }
        log.save();
    }

    interface Read { List<SetRide> run(EntityManager em); }

    private static void report(Observation log, String name, Variant v, Read read) {
        long[] micros = new long[31];
        for (int i = 0; i < micros.length; i++) micros[i] = timed(v, read);
        java.util.Arrays.sort(micros);
        long queries = SqlTrace.count("select");
        int rows = SqlTrace.events().stream().filter(e -> e.kind.equals("select")).mapToInt(e -> e.rows).sum();
        log.line("%s 쿼리 %d번, 읽은 행 %,d, 31번 실행한 중앙값 %.1fms", name, queries, rows, micros[15] / 1000.0);
    }

    private static long timed(Variant v, Read read) {
        SqlTrace.clear();
        long start = System.nanoTime();
        v.run(read::run);
        return (System.nanoTime() - start) / 1000;
    }

    @Entity(name = "Zone") static class Zone { @Id Long id; Zone() {} Zone(Long id) { this.id = id; } }
    @Entity(name = "Brand") static class Brand { @Id Long id; Brand() {} Brand(Long id) { this.id = id; } }

    // #region graph-mapping
    @Entity(name = "Bicycle") static class Bicycle {
        @Id Long id;
        @ManyToOne(fetch = FetchType.EAGER) Zone zone;       // 매핑은 즉시
        @ManyToOne(fetch = FetchType.LAZY) Brand brand;      // 매핑은 지연
        Bicycle() {}
        Bicycle(Long id, Zone zone, Brand brand) { this.id = id; this.zone = zone; this.brand = brand; }
    }
    // #endregion

    @Test @DisplayName("fetchgraph는 적은 것만, loadgraph는 적은 것에 매핑까지 더한다")
    void graphs() {
        Observation log = Observation.start("22-graphs");
        try (Variant v = Variant.of(Zone.class, Brand.class, Bicycle.class)) {
            v.run(em -> { Zone z = new Zone(1L); Brand b = new Brand(1L); em.persist(z); em.persist(b); em.persist(new Bicycle(1L, z, b)); });
            for (String kind : List.of("없음", "fetchgraph", "loadgraph")) {
                SqlTrace.clear();
                v.run(em -> {
                    // #region graph-use
                    EntityGraph<Bicycle> graph = em.createEntityGraph(Bicycle.class);
                    graph.addAttributeNodes("brand");                                         // 브랜드만 적었어요
                    var query = em.createQuery("select b from Bicycle b", Bicycle.class);
                    if (!kind.equals("없음")) query.setHint("jakarta.persistence." + kind, graph);
                    Bicycle b = query.getSingleResult();
                    // #endregion
                    log.line("%-10s 구역(EAGER) 읽음 %s, 브랜드(LAZY) 읽음 %s, SELECT %d번", kind,
                            Hibernate.isInitialized(b.zone), Hibernate.isInitialized(b.brand), SqlTrace.count("select"));
                });
            }
        }
        log.save();
        assertThat(log.text()).contains("loadgraph");
    }
}
