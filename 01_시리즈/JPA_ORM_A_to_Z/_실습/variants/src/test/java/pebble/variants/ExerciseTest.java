package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PostPersist;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Transient;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.domain.Persistable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

/** 연습문제 05, 08, 09, 12, 14, 15, 16, 22의 답을 직접 실행해 확인해요. */
class ExerciseTest {

    // --- 05 ------------------------------------------------------------------------

    // #region ex05-entity
    @Entity(name = "ForgetfulMemo") static class ForgetfulMemo implements Persistable<String> {
        @Id String id;
        String text;
        @Transient boolean isNew = true;
        @Override public String getId() { return id; }
        @Override public boolean isNew() { return isNew; }
        @PostPersist void markNotNew() { isNew = false; }   // @PostLoad를 지웠어요
    }
    // #endregion

    interface ForgetfulRepo extends JpaRepository<ForgetfulMemo, String> {}

    @Test @DisplayName("05: 읽어 온 메모를 새것으로 오해해 INSERT한다")
    void withoutPostLoad() {
        Observation log = Observation.start("ex-05");
        try (Variant v = Variant.of(ForgetfulMemo.class)) {
            v.run(em -> { ForgetfulMemo m = new ForgetfulMemo(); m.id = "m1"; m.text = "처음"; em.persist(m); });
            // #region ex05
            ForgetfulMemo read = v.call(em -> em.find(ForgetfulMemo.class, "m1"));
            read.text = "수정";
            log.line("읽어 온 메모의 isNew: %s", read.isNew());
            SqlTrace.clear();
            try {
                v.run(em -> new JpaRepositoryFactory(em).getRepository(ForgetfulRepo.class)
                        .save(read));
                log.line("저장 성공");
            } catch (RuntimeException e) {
                log.line("save: %s", Ch08EntityTest.root(e));
            }
            // #endregion
            log.line("INSERT %d번, DB의 내용 = %s", SqlTrace.count("insert"), v.check(String.class, "select text from ForgetfulMemo where id = 'm1'"));
            assertThat(v.check(String.class, "select text from ForgetfulMemo where id = 'm1'")).isEqualTo("처음");
        }
        log.save();
    }

    // --- 08 ------------------------------------------------------------------------

    // #region ex08
    @Entity(name = "SetterStop") static class SetterStop {
        private Long id;
        private String name;
        @Id public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name.strip(); }   // 옮겼어요
    }
    // #endregion

    @Test @DisplayName("08: setter로 옮겨도 읽을 때 값이 달라져 UPDATE가 나간다")
    void stripInSetter() {
        Observation log = Observation.start("ex-08");
        try (Variant v = Variant.of(SetterStop.class)) {
            SqlTrace.verify(() -> v.jdbc.update("insert into SetterStop (id, name) values (1, ' 가람역 ')"));
            for (String when : List.of("첫 번째 읽기", "두 번째 읽기")) {
                SqlTrace.clear();
                v.run(em -> em.find(SetterStop.class, 1L));
                log.line("%s: UPDATE %d번", when, SqlTrace.count("update"));
            }
            log.line("DB에 남은 이름의 길이 %d글자", v.check(Integer.class, "select char_length(name) from SetterStop where id = 1"));
        }
        log.save();
    }

    // --- 09 ------------------------------------------------------------------------

    @Entity(name = "OneByOne") static class OneByOne {
        @Id @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "oneByOne")
        @SequenceGenerator(name = "oneByOne", sequenceName = "one_by_one", allocationSize = 1) Long id;
    }

    @Entity(name = "Mismatch") static class Mismatch {
        @Id @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "mismatch")
        @SequenceGenerator(name = "mismatch", sequenceName = "one_by_one_db", allocationSize = 50) Long id;
    }

    @Test @DisplayName("09: 1개씩 받으면 다섯 번, 간격이 다르면 시작할 때 멈춘다")
    @EnabledIfSystemProperty(named = "pebble.db", matches = "postgres")
    void allocationSize() {
        Observation log = Observation.start("ex-09");
        try (Variant v = Variant.of(OneByOne.class)) {
            SqlTrace.clear();
            v.run(em -> { for (int i = 0; i < 5; i++) em.persist(new OneByOne()); });
            log.line("allocationSize = 1, 다섯 건: nextval %d번, INSERT %d번", SqlTrace.count("select"), SqlTrace.count("insert"));
            assertThat(SqlTrace.count("select")).isEqualTo(5);
            v.jdbc.execute("drop sequence if exists one_by_one_db");
            v.jdbc.execute("create sequence one_by_one_db increment by 1");
            v.jdbc.execute("create table if not exists Mismatch (id bigint primary key)");
        }
        try (Variant v = Variant.of(Map.of("jakarta.persistence.schema-generation.database.action", "validate"), Mismatch.class)) {
            log.line("1씩 증가하는 시퀀스 + allocationSize = 50: 시작했어요");
        } catch (RuntimeException e) {
            log.line("1씩 증가하는 시퀀스 + allocationSize = 50: %s", Ch08EntityTest.root(e));
        }
        try (Variant v = Variant.of()) { v.jdbc.execute("drop table Mismatch"); v.jdbc.execute("drop sequence one_by_one_db"); }
        log.save();
    }

    // --- 12 ------------------------------------------------------------------------

    @Test @DisplayName("12: 주인이 아닌 목록에서만 빼면 외래키는 그대로다")
    void removeFromInverseSide() {
        Observation log = Observation.start("ex-12");
        try (Variant v = Variant.of(Ch12OwnerTest.Rack.class, Ch12OwnerTest.Cycle.class)) {
            v.run(em -> { var rack = new Ch12OwnerTest.Rack(1L); em.persist(rack); var c = new Ch12OwnerTest.Cycle(1L); em.persist(c); rack.park(c); });
            SqlTrace.clear();
            // #region ex12
            v.run(em -> {
                Ch12OwnerTest.Rack rack = em.find(Ch12OwnerTest.Rack.class, 1L);
                Ch12OwnerTest.Cycle cycle = rack.cycles.getFirst();
                rack.cycles.remove(cycle);      // cycle.rack은 그대로 뒀어요
            });
            // #endregion
            Long fk = v.check(Long.class, "select rack_id from Cycle where id = 1");
            log.line("UPDATE %d번, 외래키 = %s", SqlTrace.count("update"), fk);
            log.line("다시 읽은 목록 %d대", v.<Integer>call(em -> em.find(Ch12OwnerTest.Rack.class, 1L).cycles.size()));
            assertThat(fk).isEqualTo(1L);
        }
        log.save();
    }

    // --- 14 ------------------------------------------------------------------------

    @Entity(name = "KeepDraft") static class KeepDraft {
        @Id Long id;
        @OneToMany(mappedBy = "draft", cascade = CascadeType.ALL)              // orphanRemoval을 지웠어요
        List<KeepPhoto> photos = new ArrayList<>();
    }

    @Entity(name = "KeepPhoto") static class KeepPhoto {
        @Id Long id;
        @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "draft_id") KeepDraft draft;
    }

    @Test @DisplayName("14: orphanRemoval이 없으면 목록에서 뺀 사진은 남고, 초안을 지우면 함께 지워진다")
    void withoutOrphanRemoval() {
        Observation log = Observation.start("ex-14");
        try (Variant v = Variant.of(KeepDraft.class, KeepPhoto.class)) {
            v.run(em -> {
                KeepDraft d = new KeepDraft(); d.id = 1L;
                for (long i = 1; i <= 3; i++) { KeepPhoto p = new KeepPhoto(); p.id = i; p.draft = d; d.photos.add(p); }
                em.persist(d);
            });
            SqlTrace.clear();
            // #region ex14
            v.run(em -> em.find(KeepDraft.class, 1L).photos.removeFirst());   // 목록에서만 빼요
            log.line("목록에서만 빼면:       DELETE %d번, UPDATE %d번, 남은 사진 %d장",
                    SqlTrace.count("delete"), SqlTrace.count("update"), photos(v));
            SqlTrace.clear();
            v.run(em -> {
                KeepPhoto photo = em.find(KeepDraft.class, 1L).photos.removeFirst();
                photo.draft = null;                                           // 주인 쪽도 끊어요
            });
            log.line("주인 쪽까지 끊으면:    DELETE %d번, UPDATE %d번, 남은 사진 %d장",
                    SqlTrace.count("delete"), SqlTrace.count("update"), photos(v));
            SqlTrace.clear();
            v.run(em -> em.remove(em.find(KeepDraft.class, 1L)));
            log.line("초안을 지우면:         DELETE %d번, 남은 사진 %d장",
                    SqlTrace.count("delete"), photos(v));
            // #endregion
            assertThat(photos(v)).isEqualTo(1);
        }
        log.save();
    }

    private static int photos(Variant v) { return v.check(Integer.class, "select count(*) from KeepPhoto"); }

    // --- 15 ------------------------------------------------------------------------

    @Test @DisplayName("15: 자식 타입으로 조회하면 부모 표와 한 번만 조인한다")
    void joinedChild() {
        Observation log = Observation.start("ex-15");
        try (Variant v = Variant.of(Ch15StructureTest.JPass.class, Ch15StructureTest.JSingle.class, Ch15StructureTest.JMonth.class)) {
            v.run(em -> { var p = new Ch15StructureTest.JSingle(); p.id = 1L; em.persist(p); });
            for (String jpql : List.of("select p from JSingle p", "select p from JPass p")) {
                SqlTrace.clear();
                v.run(em -> em.createQuery(jpql).getResultList());
                String sql = SqlTrace.events().stream().filter(e -> e.kind.equals("select")).findFirst().orElseThrow().sql;
                log.line("%s: 조인 %d번", jpql, sql.split(" join ", -1).length - 1).sql().line("");
            }
        }
        log.save();
    }

    // --- 16 ------------------------------------------------------------------------

    @Test @DisplayName("16: order by에서만 건너가도 거치대 없는 자전거는 사라진다")
    void implicitJoinInOrderBy() {
        Observation log = Observation.start("ex-16");
        try (Variant v = Variant.of(Ch16PathTest.Rack.class, Ch16PathTest.Cycle.class)) {
            v.run(em -> { var r = new Ch16PathTest.Rack(1L, "정문"); em.persist(r); em.persist(new Ch16PathTest.Cycle(1L, r)); em.persist(new Ch16PathTest.Cycle(2L, null)); });
            for (String jpql : List.of("select c.id from Cycle c order by c.rack.name", "select c.id from Cycle c left join c.rack k order by k.name")) {
                SqlTrace.clear();
                List<Long> ids = v.call(em -> em.createQuery(jpql, Long.class).getResultList());
                log.line("%s", jpql).line("  → %d행", ids.size()).sql().line("");
            }
        }
        log.save();
    }

    // --- 22 ------------------------------------------------------------------------

    @Entity(name = "TwoSetRide") static class TwoSetRide {
        @Id Long id;
        // #region ex22
        @OneToMany(mappedBy = "ride") Set<TwoSetCharge> charges = new LinkedHashSet<>();
        @OneToMany(mappedBy = "ride") Set<TwoSetPhoto> photos = new LinkedHashSet<>();
        // #endregion
    }
    @Entity(name = "TwoSetCharge") static class TwoSetCharge { @Id Long id; @ManyToOne(fetch = FetchType.LAZY) TwoSetRide ride; }
    @Entity(name = "TwoSetPhoto") static class TwoSetPhoto { @Id Long id; @ManyToOne(fetch = FetchType.LAZY) TwoSetRide ride; }

    @Test @DisplayName("22: 둘 다 Set이면 목록은 맞지만 SQL이 읽는 행은 그대로 12행이다")
    void twoSets() {
        Observation log = Observation.start("ex-22");
        try (Variant v = Variant.of(TwoSetRide.class, TwoSetCharge.class, TwoSetPhoto.class)) {
            v.run(em -> {
                TwoSetRide ride = new TwoSetRide(); ride.id = 1L; em.persist(ride);
                for (long i = 1; i <= 3; i++) { TwoSetCharge c = new TwoSetCharge(); c.id = i; c.ride = ride; em.persist(c); }
                for (long i = 1; i <= 4; i++) { TwoSetPhoto p = new TwoSetPhoto(); p.id = i; p.ride = ride; em.persist(p); }
            });
            SqlTrace.clear();
            v.run(em -> {
                TwoSetRide ride = em.createQuery("select r from TwoSetRide r left join fetch r.charges left join fetch r.photos", TwoSetRide.class).getSingleResult();
                int rows = SqlTrace.events().stream().filter(e -> e.kind.equals("select")).mapToInt(e -> e.rows).sum();
                log.line("SQL이 읽은 행 %d, 결제 %d개, 사진 %d개", rows, ride.charges.size(), ride.photos.size());
                assertThat(rows).isEqualTo(12);
                assertThat(ride.charges).hasSize(3);
            });
        }
        log.save();
    }
}
