package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 12장. 객체가 가리키는 방향과 외래키 방향은 왜 다를까? */
class Ch12OwnerTest {

    // #region bidirectional
    @Entity(name = "Rack") static class Rack {   // 거치대. 자전거가 여러 대 꽂혀요
        @Id Long id;
        @OneToMany(mappedBy = "rack")   // "외래키는 Cycle.rack이 써요"
        List<Cycle> cycles = new ArrayList<>();
        Rack() {}
        Rack(Long id) { this.id = id; }

        void park(Cycle cycle) {   // 양쪽을 함께 바꾸는 편의 메서드
            if (cycle.rack != null) cycle.rack.cycles.remove(cycle);
            cycle.rack = this;
            cycles.add(cycle);
        }
    }

    @Entity(name = "Cycle") static class Cycle {
        @Id Long id;
        @ManyToOne(fetch = FetchType.LAZY)
        @JoinColumn(name = "rack_id")   // 외래키 열. 이쪽이 관계의 주인이에요
        Rack rack;
        Cycle() {}
        Cycle(Long id) { this.id = id; }
    }
    // #endregion

    @Test @DisplayName("외래키는 주인 쪽을 바꿔야 바뀐다")
    void owner() {
        Observation log = Observation.start("12-owner");
        try (Variant v = Variant.of(Rack.class, Cycle.class)) {
            v.run(em -> { em.persist(new Rack(1L)); em.persist(new Rack(2L)); for (long i = 1; i <= 3; i++) em.persist(new Cycle(i)); });
            // #region three-ways
            v.run(em -> {   // 컬렉션에만 넣기
                em.find(Rack.class, 1L).cycles.add(em.find(Cycle.class, 1L));
                SqlTrace.clear();
            });
            log.line("컬렉션에만:  UPDATE %d번, 외래키 = %s", SqlTrace.count("update"),
                    rackOf(v, 1));
            v.run(em -> {   // 주인 쪽만 바꾸기
                Rack rack = em.find(Rack.class, 1L);
                rack.cycles.size();
                em.find(Cycle.class, 2L).rack = rack;
                em.flush();
                log.line("주인 쪽만:   외래키 = %s, 그런데 메모리의 목록은 %d대", 1,
                        rack.cycles.size());
                em.refresh(rack);
                log.line("               다시 읽은 뒤의 목록은 %d대", rack.cycles.size());
            });
            v.run(em -> {   // 양쪽을 함께 바꾸기
                Rack rack = em.find(Rack.class, 1L);
                rack.park(em.find(Cycle.class, 3L));
                log.line("편의 메서드: 메모리의 목록 %d대", rack.cycles.size());
            });
            // #endregion
            log.line("               외래키 = %s", rackOf(v, 3));
            assertThat(rackOf(v, 1)).isNull();
            assertThat(rackOf(v, 2)).isEqualTo(1L);
            assertThat(rackOf(v, 3)).isEqualTo(1L);
        }
        log.save();
    }

    @Test @DisplayName("다른 거치대로 옮길 때 옛 목록에서도 빼야 한다")
    void move() {
        Observation log = Observation.start("12-move");
        try (Variant v = Variant.of(Rack.class, Cycle.class)) {
            v.run(em -> { Rack one = new Rack(1L); em.persist(one); em.persist(new Rack(2L)); Cycle c = new Cycle(1L); em.persist(c); one.park(c); });
            v.run(em -> {
                Rack one = em.find(Rack.class, 1L), two = em.find(Rack.class, 2L);
                Cycle c = one.cycles.getFirst();
                c.rack = two; two.cycles.add(c);                     // 옛 목록에서 빼는 것을 잊었어요
                log.line("빼지 않으면: 1번 거치대 %d대, 2번 거치대 %d대 (실제 자전거는 1대)", one.cycles.size(), two.cycles.size());
            });
            v.run(em -> {
                Rack one = em.find(Rack.class, 1L), two = em.find(Rack.class, 2L);
                one.park(two.cycles.getFirst());
                log.line("park를 쓰면: 1번 거치대 %d대, 2번 거치대 %d대", one.cycles.size(), two.cycles.size());
            });
        }
        log.save();
    }

    private static Long rackOf(Variant v, long cycle) { return v.check(Long.class, "select rack_id from Cycle where id = ?", cycle); }

    // #region unidirectional
    @Entity(name = "Rack2") static class RackWithJoinColumn {
        @Id Long id;
        @OneToMany @JoinColumn(name = "rack_id") List<PlainCycle> cycles = new ArrayList<>();   // 목록 쪽이 주인이에요
    }

    @Entity(name = "Rack3") static class RackWithJoinTable {
        @Id Long id;
        // 아무것도 안 적으면 연결 표가 생겨요
        @OneToMany List<PlainCycle> cycles = new ArrayList<>();
    }

    @Entity(name = "PlainCycle") static class PlainCycle {   // 거치대를 전혀 몰라요
        @Id Long id;
        PlainCycle() {}
        PlainCycle(Long id) { this.id = id; }
    }
    // #endregion

    @Test @DisplayName("단방향 일대다는 UPDATE나 연결 표가 더 필요하다")
    void unidirectional() {
        Observation log = Observation.start("12-unidirectional");
        SqlTrace.clear();
        try (Variant v = Variant.of(RackWithJoinColumn.class, RackWithJoinTable.class, PlainCycle.class)) {
            log.line("만들어진 표");
            SqlTrace.events().stream().filter(e -> e.kind.equals("create")).forEach(e -> log.line("  %s", e.sql));
            SqlTrace.clear();
            v.run(em -> {
                RackWithJoinColumn r = new RackWithJoinColumn(); r.id = 1L;
                for (long i = 1; i <= 2; i++) { PlainCycle c = new PlainCycle(i); em.persist(c); r.cycles.add(c); }
                em.persist(r);
            });
            log.line("").line("@JoinColumn: 자전거 두 대를 꽂으며 저장").sql();
            SqlTrace.clear();
            v.run(em -> {
                RackWithJoinTable r = new RackWithJoinTable(); r.id = 1L;
                for (long i = 3; i <= 4; i++) { PlainCycle c = new PlainCycle(i); em.persist(c); r.cycles.add(c); }
                em.persist(r);
            });
            log.line("").line("연결 표: 자전거 두 대를 꽂으며 저장").sql();
        }
        log.save();
    }
}
