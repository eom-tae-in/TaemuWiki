package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 14장. 부모를 저장·삭제하면 자식도 따라가야 할까? 실험용 표만 써요. */
class Ch14LifecycleTest {

    // #region draft
    @Entity(name = "Draft") static class Draft {                      // 고장 신고 초안
        @Id Long id;
        @OneToMany(mappedBy = "draft", cascade = CascadeType.ALL, orphanRemoval = true)
        List<Photo> photos = new ArrayList<>();   // 초안에만 속한 임시 사진
        Draft() {}
        Draft(Long id) { this.id = id; }
        void attach(Photo photo) { photo.draft = this; photos.add(photo); }
        void detach(Photo photo) { photos.remove(photo); photo.draft = null; }
    }

    @Entity(name = "Photo") static class Photo {
        @Id Long id;
        @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "draft_id") Draft draft;
        Photo() {}
        Photo(Long id) { this.id = id; }
    }
    // #endregion

    // cascade가 없는 쪽: 독립적인 결제 이력
    @Entity(name = "Ride") static class Ride {
        @Id Long id;
        @OneToMany(mappedBy = "ride") List<Pay> pays = new ArrayList<>();
        Ride() {}
        Ride(Long id) { this.id = id; }
    }

    @Entity(name = "Pay") static class Pay {
        @Id Long id;
        @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "ride_id") Ride ride;
        Pay() {}
        Pay(Long id, Ride ride) { this.id = id; this.ride = ride; }
    }

    private static Draft draftWithPhotos(long id, int photos) {
        Draft d = new Draft(id);
        for (int i = 1; i <= photos; i++) d.attach(new Photo(id * 10 + i));
        return d;
    }

    @Test @DisplayName("부모만 저장했을 때 자식은 어떻게 되나")
    void persist() {
        Observation log = Observation.start("14-persist");
        try (Variant v = Variant.of(Draft.class, Photo.class, Ride.class, Pay.class)) {
            // #region persist
            // cascade가 있는 부모만 저장
            v.run(em -> em.persist(draftWithPhotos(1, 2)));
            v.run(em -> {   // cascade가 없는 부모만 저장
                Ride ride = new Ride(1L);
                ride.pays.add(new Pay(1L, ride));
                em.persist(ride);
            });
            // #endregion
            log.line("cascade 있음: 사진 %d장 저장됨", v.check(Integer.class, "select count(*) from Photo"));
            log.line("cascade 없음: 결제 %d건 저장됨 (예외도 없어요)", v.check(Integer.class, "select count(*) from Pay"));
            // #region transient
            // 저장 안 한 부모를 가리키는 자식
            assertThatThrownBy(() -> v.run(em -> em.persist(new Pay(2L, new Ride(2L)))))
            // #endregion
                    .satisfies(e -> log.line("저장 안 한 부모를 가리키면: %s: %s", Ch08EntityTest.root(e).split(":")[0],
                            Ch08EntityTest.root(e).replaceAll("^[^:]*: ", "").replaceAll("pebble[.\\w]*[$]", "")));
        }
        log.save();
    }

    @Test @DisplayName("컬렉션에서 뺀 자식은 orphanRemoval이 있을 때만 지워진다")
    void orphan() {
        Observation log = Observation.start("14-orphan");
        try (Variant v = Variant.of(Draft.class, Photo.class, Ride.class, Pay.class)) {
            v.run(em -> { em.persist(draftWithPhotos(1, 3)); Ride r = new Ride(1L); em.persist(r); em.persist(new Pay(1L, r)); });
            v.run(em -> { Draft d = em.find(Draft.class, 1L); d.photos.size(); SqlTrace.clear(); d.photos.removeFirst(); });
            log.line("orphanRemoval이 있는 목록에서 빼면").sql();
            SqlTrace.clear();
            v.run(em -> { Ride r = em.find(Ride.class, 1L); r.pays.size(); SqlTrace.clear(); r.pays.clear(); });
            log.line("").line("orphanRemoval이 없는 목록을 비우면").sql();
            // #region replaced
            assertThatThrownBy(() -> v.run(em -> em.find(Draft.class, 1L).photos = new ArrayList<>()))   // 목록을 통째로 갈아 끼웠어요
            // #endregion
                    .satisfies(e -> log.line("").line("목록을 새 ArrayList로 바꾸면: %s", Ch08EntityTest.root(e).replaceAll("pebble[.\\w]*[$]", "")));
        }
        log.save();
    }

    // DB가 지우는 쪽
    // #region on-delete
    @Entity(name = "Box") static class Box {
        @Id Long id;
        Box() {} Box(Long id) { this.id = id; }
    }

    @Entity(name = "Item") static class Item {
        @Id Long id;
        @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "box_id")
        // 표를 만들 때 on delete cascade를 붙여요. Hibernate 기능이에요
        @OnDelete(action = OnDeleteAction.CASCADE)
        Box box;
        Item() {}
        Item(Long id, Box box) { this.id = id; this.box = box; }
    }
    // #endregion

    @Test @DisplayName("부모를 지우는 네 가지 방법의 SQL")
    void delete() {
        Observation log = Observation.start("14-delete");
        try (Variant v = Variant.of(Draft.class, Photo.class, Box.class, Item.class)) {
            v.run(em -> { for (long i = 1; i <= 3; i++) em.persist(draftWithPhotos(i, 3)); Box b = new Box(1L); em.persist(b); for (long i = 1; i <= 3; i++) em.persist(new Item(i, b)); });
            SqlTrace.clear();
            v.run(em -> em.remove(em.find(Draft.class, 1L)));
            log.line("em.remove + cascade: SELECT %d번, DELETE %d번", SqlTrace.count("select"), SqlTrace.count("delete"));
            SqlTrace.clear();
            assertThatThrownBy(() -> v.run(em -> em.createQuery("delete from Draft d where d.id = 2").executeUpdate()))
                    .satisfies(e -> log.line("벌크 DELETE로 부모만: %s", Ch08EntityTest.root(e).split(":")[0]));
            SqlTrace.clear();
            // #region bulk
            v.run(em -> {
                em.createQuery("delete from Photo p where p.draft.id = :id")
                        .setParameter("id", 2L).executeUpdate();
                em.createQuery("delete from Draft d where d.id = :id")
                        .setParameter("id", 2L).executeUpdate();
            });
            // #endregion
            log.line("벌크 DELETE로 자식 먼저: SELECT %d번, DELETE %d번", SqlTrace.count("select"), SqlTrace.count("delete"));
            SqlTrace.clear();
            v.run(em -> em.remove(em.find(Box.class, 1L)));
            log.line("DB의 on delete cascade: SELECT %d번, DELETE %d번, 남은 자식 %d개", SqlTrace.count("select"), SqlTrace.count("delete"),
                    v.check(Integer.class, "select count(*) from Item"));
        }
        log.save();
    }

    // #region dangerous
    @Entity(name = "Trip2") static class Trip {
        @Id Long id;
        Trip() {} Trip(Long id) { this.id = id; }
    }

    @Entity(name = "Memo2") static class Memo {
        @Id Long id;
        // 자식이 부모에게 삭제를 전파해요
        @ManyToOne(cascade = CascadeType.ALL) Trip trip;
        Memo() {}
        Memo(Long id, Trip trip) { this.id = id; this.trip = trip; }
    }
    // #endregion

    @Test @DisplayName("ManyToOne에 cascade REMOVE를 걸면 메모를 지우다 대여를 지운다")
    void removeUpwards() {
        Observation log = Observation.start("14-upwards");
        try (Variant v = Variant.of(Trip.class, Memo.class)) {
            v.run(em -> { em.persist(new Memo(1L, new Trip(1L))); Trip two = new Trip(2L); em.persist(two); em.persist(new Memo(2L, two)); em.persist(new Memo(3L, two)); });
            v.run(em -> em.remove(em.find(Memo.class, 1L)));
            log.line("메모가 하나뿐인 대여: 메모를 지운 뒤 대여 %d건 (2건이어야 해요)", v.check(Integer.class, "select count(*) from Trip2"));
            assertThatThrownBy(() -> v.run(em -> em.remove(em.find(Memo.class, 2L))))
                    .satisfies(e -> log.line("메모가 둘인 대여: 하나를 지우면 %s", Ch08EntityTest.root(e).split(":")[0]));
            assertThat(v.check(Integer.class, "select count(*) from Trip2")).isEqualTo(1);
        }
        log.save();
    }
}
