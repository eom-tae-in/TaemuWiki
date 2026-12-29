package pebble.variants;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Basic;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 20장. 프록시가 속이지 못하는 곳과 즉시 로딩의 쿼리 수. */
class Ch20ProxyTest {

    // #region peek
    @Entity(name = "Dock") static class Dock {
        @Id Long id;
        String name;   // 같은 패키지에서 바로 읽을 수 있어요
        Dock() {}
        Dock(Long id, String name) { this.id = id; this.name = name; }
        String getName() { return name; }
        // final이라 하위 클래스가 가로챌 수 없어요
        final String getNameFinal() {
            return name;
        }
        // #region peek-direct
        // 상대의 필드를 직접 읽어요
        boolean hasSameName(Dock other) {
            return name.equals(other.name);
        }
        boolean hasSameNameSafely(Dock other) { return name.equals(other.getName()); }
        // #endregion
    }
    // #endregion

    @Entity(name = "LazyTrip") static class LazyTrip {
        @Id Long id; @ManyToOne(fetch = FetchType.LAZY) Dock dock;
        LazyTrip() {} LazyTrip(Long id, Dock dock) { this.id = id; this.dock = dock; }
    }

    @Entity(name = "EagerTrip") static class EagerTrip {
        @Id Long id; @ManyToOne(fetch = FetchType.EAGER) Dock dock;                    // @ManyToOne의 기본값과 같아요
        EagerTrip() {} EagerTrip(Long id, Dock dock) { this.id = id; this.dock = dock; }
    }

    @Entity(name = "Note") static class Note {
        @Id Long id; String title; @Basic(fetch = FetchType.LAZY) String body;
        Note() {} Note(Long id, String title, String body) { this.id = id; this.title = title; this.body = body; }
    }

    @Entity(name = "Trail") @org.hibernate.annotations.Immutable static final class Trail {              // final 클래스예요
        @Id Long id; String name;
        Trail() {} Trail(Long id, String name) { this.id = id; this.name = name; }
    }

    @Entity(name = "Walk") static class Walk {
        @Id Long id; @ManyToOne(fetch = FetchType.LAZY) Trail trail;
        Walk() {} Walk(Long id, Trail trail) { this.id = id; this.trail = trail; }
    }

    @Test @DisplayName("프록시의 필드를 직접 읽거나 final 메서드를 부르면 null이 나온다")
    void fieldAccess() {
        Observation log = Observation.start("20-field");
        try (Variant v = Variant.of(Dock.class, LazyTrip.class)) {
            v.run(em -> { Dock d = new Dock(1L, "정문"); em.persist(d); em.persist(new Dock(2L, "정문")); em.persist(new LazyTrip(1L, d)); });
            v.run(em -> {
                // #region field
                Dock real = em.find(Dock.class, 2L);
                Dock proxy = em.find(LazyTrip.class, 1L).dock;                   // 아직 읽지 않은 프록시
                log.line("필드 직접 읽기         %s", proxy.name);
                log.line("final 메서드           %s", proxy.getNameFinal());
                log.line("hasSameName            %s", real.hasSameName(proxy));
                log.line("hasSameNameSafely      %s", real.hasSameNameSafely(proxy));
                log.line("읽은 뒤 필드 직접 읽기 %s (읽었나 %s)", proxy.name, Hibernate.isInitialized(proxy));
                log.line("unproxy로 꺼낸 원본    %s", Hibernate.unproxy(proxy, Dock.class).name);
                // #endregion
            });
        }
        log.save();
    }

    @Test @DisplayName("EAGER는 언제 읽을지만 정한다. find는 조인하고 JPQL은 하나씩 더 읽는다")
    void eager() {
        Observation log = Observation.start("20-eager");
        try (Variant v = Variant.of(Dock.class, EagerTrip.class)) {
            v.run(em -> {
                List<Dock> docks = new ArrayList<>();
                for (long i = 1; i <= 3; i++) { Dock d = new Dock(i, "대여소" + i); em.persist(d); docks.add(d); }
                for (long i = 1; i <= 4; i++) em.persist(new EagerTrip(i, docks.get((int) Math.min(i - 1, 2))));
            });
            SqlTrace.clear();
            v.run(em -> em.find(EagerTrip.class, 1L));
            log.line("find 한 번").sql().line("");
            v.run(em -> em.createQuery("select t from EagerTrip t order by t.id", EagerTrip.class).getResultList());      // 연관을 읽는 코드가 없어요
            log.line("JPQL 한 번 (대여 4건, 대여소 3곳)").sql();
        }
        log.save();
    }

    @Test @DisplayName("향상을 켜지 않으면 @Basic(LAZY)는 무시되고, final 클래스는 프록시를 만들 수 없다")
    void ignored() {
        Observation log = Observation.start("20-ignored");
        try (Variant v = Variant.of(Note.class, Trail.class, Walk.class)) {
            v.run(em -> { em.persist(new Note(1L, "브레이크", "아주 긴 본문")); Trail t = new Trail(1L, "강변길"); em.persist(t); em.persist(new Walk(1L, t)); });
            SqlTrace.clear();
            v.run(em -> em.find(Note.class, 1L));
            log.line("@Basic(LAZY) 본문이 있는 엔티티를 find").sql().line("");
            v.run(em -> {
                Walk walk = em.find(Walk.class, 1L);
                log.line("LAZY로 적은 final 클래스 연관: 읽었나 %s, 클래스 %s", Hibernate.isInitialized(walk.trail), walk.trail.getClass().getSimpleName());
            });
            log.sql();
        }
        log.save();
    }
}
