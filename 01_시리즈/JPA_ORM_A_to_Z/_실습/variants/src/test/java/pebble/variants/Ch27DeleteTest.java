package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PreRemove;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Version;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.annotations.UpdateTimestamp;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

/** 27장. 벌크가 건너뛰는 것들과 네 가지 삭제. */
class Ch27DeleteTest {

    // #region audited
    @Entity(name = "Notice") static class Notice {
        @Id Long id;
        String text;
        @UpdateTimestamp Instant updatedAt;   // Hibernate가 UPDATE 때 채워요
        int callbacks;
        @PreUpdate void changed() { callbacks++; }          // JPA 생명주기 콜백이에요
        Notice() {}
        Notice(Long id, String text) { this.id = id; this.text = text; }
    }
    // #endregion

    @Test @DisplayName("벌크 UPDATE는 콜백도 수정 시각도 건너뛴다")
    void callbacks() {
        Observation log = Observation.start("27-callbacks");
        try (Variant v = Variant.of(Notice.class)) {
            v.run(em -> { em.persist(new Notice(1L, "처음")); em.persist(new Notice(2L, "처음")); });
            Instant old = Instant.parse("2020-01-01T00:00:00Z");
            v.run(em -> em.createQuery("update Notice n set n.updatedAt = :old").setParameter("old", old).executeUpdate());   // 오래전에 고친 글로 만들어요
            SqlTrace.clear();
            v.run(em -> em.find(Notice.class, 1L).text = "엔티티로 바꿈");
            v.run(em -> em.createQuery("update Notice n set n.text = '벌크로 바꿈' where n.id = 2").executeUpdate());
            SqlTrace.events().stream().filter(e -> e.kind.equals("update")).forEach(e -> log.line("%s", e.sql));
            for (long id = 1; id <= 2; id++) {
                long key = id;
                Notice found = v.call(em -> em.find(Notice.class, key));
                log.line("%d번 %-8s 수정 시각 %s, 콜백 %d번", key, found.text, found.updatedAt.equals(old) ? "2020년 그대로" : "방금으로 바뀜", found.callbacks);
                assertThat(found.updatedAt.equals(old)).isEqualTo(id == 2);
            }
        }
        log.save();
    }

    // #region parent-child
    @Entity(name = "Album") static class Album {
        @Id Long id;
        @OneToMany(mappedBy = "album", cascade = CascadeType.ALL, orphanRemoval = true) List<Picture> pictures = new ArrayList<>();
        @PreRemove void removing() { removed++; }
        static int removed;
        Album() {}
        Album(Long id, int count) { this.id = id; for (int i = 0; i < count; i++) pictures.add(new Picture(id * 10 + i, this)); }
    }
    @Entity(name = "Picture") static class Picture {
        @Id Long id;
        @ManyToOne(fetch = FetchType.LAZY) Album album;
        Picture() {}
        Picture(Long id, Album album) { this.id = id; this.album = album; }
    }
    // #endregion

    // #region repository
    interface Albums extends JpaRepository<Album, Long> {
        long deleteByIdGreaterThanEqual(Long id);   // 파생 삭제
        // JPQL 벌크 삭제
        @Modifying @Query("delete from Album a "
                + "where a.id >= :id") int deleteBulk(Long id);
    }
    // #endregion

    @Test @DisplayName("삭제 방법마다 SQL 수와 연쇄 삭제가 다르다")
    void deletes() {
        Observation log = Observation.start("27-deletes");
        try (Variant v = Variant.of(Album.class, Picture.class)) {
            record Way(String name, java.util.function.Consumer<Albums> work) {}
            for (Way way : List.of(new Way("deleteAll()", Albums::deleteAll),
                    new Way("deleteByIdGreaterThanEqual(1)", a -> a.deleteByIdGreaterThanEqual(1L)),
                    new Way("deleteAllInBatch()", Albums::deleteAllInBatch),
                    new Way("@Query delete", a -> a.deleteBulk(1L)))) {
                v.run(em -> { em.createQuery("delete from Picture p").executeUpdate(); em.createQuery("delete from Album a").executeUpdate(); });
                v.run(em -> { em.persist(new Album(1L, 2)); em.persist(new Album(2L, 2)); em.persist(new Album(3L, 2)); });
                Album.removed = 0;
                SqlTrace.clear();
                String result = "성공";
                try { v.run(em -> way.work().accept(new JpaRepositoryFactory(em).getRepository(Albums.class))); }
                catch (RuntimeException e) { result = "실패: 외래키 위반"; assertThat(Ch08EntityTest.root(e).toLowerCase()).contains("foreign key"); }
                log.line("%-31s select %d, delete 문장 %d, 삭제 콜백 %d, %s", way.name(), SqlTrace.count("select"), SqlTrace.count("delete"), Album.removed, result);
            }
        }
        log.save();
    }

    // #region version-field
    @Entity(name = "Draft") static class Draft {
        @Id Long id;
        String text;
        @Version int version;
        Draft() {}
        Draft(Long id, String text) { this.id = id; this.text = text; }
    }
    // #endregion

    @Test @DisplayName("관리 중인 엔티티의 버전 필드를 손으로 바꿔도 검사에는 쓰이지 않는다")
    void versionByHand() {
        Observation log = Observation.start("26-version-by-hand");
        try (Variant v = Variant.of(Draft.class)) {
            v.run(em -> em.persist(new Draft(1L, "처음")));
            v.run(em -> em.find(Draft.class, 1L).text = "누군가 고침");              // 지금 버전은 1이에요
            SqlTrace.clear();
            // #region by-hand
            v.run(em -> {
                Draft draft = em.find(Draft.class, 1L);
                draft.version = 0;   // 화면이 들고 있던 옛 버전을 넣었어요
                draft.text = "옛 화면에서 고침";
            });
            // #endregion
            log.sql().line("커밋됨: %s", v.<String>call(em -> em.find(Draft.class, 1L).text));
            // #region merge
            Draft old = new Draft(1L, "옛 화면에서 고침");
            old.version = 0;
            try { v.run(em -> em.merge(old)); log.line("merge 통과"); }
            catch (RuntimeException e) { log.line("같은 값을 merge로: %s", e.getClass().getSimpleName()); }
            // #endregion
        }
        log.save();
    }
}
