package pebble.variants;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Persistable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

/** 05장. Spring Data JPA의 save는 새 객체인지 어떻게 알아낼까? */
class Ch05NewDetectionTest {

    // #region entities
    @Entity(name = "GeneratedMemo") static class GeneratedMemo {     // 키를 DB가 만들어요
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
        String text;
    }

    // 키를 우리가 정하고, 버전이 없어요
    @Entity(name = "AssignedMemo") static class AssignedMemo {
        @Id String id;
        String text;
    }

    // 키를 우리가 정하고, null이 될 수 있는 버전이 있어요
    @Entity(name = "VersionedMemo") static class VersionedMemo {
        @Id String id;
        @Version Integer version;
        String text;
    }

    @Entity(name = "PersistableMemo") static class PersistableMemo implements Persistable<String> {   // 스스로 알려 줘요
        @Id String id;
        String text;
        @Transient boolean isNew = true;

        @Override public String getId() { return id; }
        @Override public boolean isNew() { return isNew; }
        // 저장했거나 읽어 왔으면 새것이 아니에요
        @PostPersist @PostLoad void markNotNew() {
            this.isNew = false;
        }
    }
    // #endregion

    @Entity(name = "PrimitiveVersionMemo") static class PrimitiveVersionMemo {   // 버전이 int예요
        @Id String id;
        @Version int version;
        String text;
    }

    interface GeneratedRepo extends JpaRepository<GeneratedMemo, Long> {}
    interface AssignedRepo extends JpaRepository<AssignedMemo, String> {}
    interface VersionedRepo extends JpaRepository<VersionedMemo, String> {}
    interface PersistableRepo extends JpaRepository<PersistableMemo, String> {}
    interface PrimitiveRepo extends JpaRepository<PrimitiveVersionMemo, String> {}

    @Test @DisplayName("save가 persist로 갈지 merge로 갈지")
    void whichPath() {
        Observation log = Observation.start("05-paths");
        try (Variant v = Variant.of(GeneratedMemo.class, AssignedMemo.class, VersionedMemo.class,
                PersistableMemo.class, PrimitiveVersionMemo.class)) {
            save(v, log, "생성 키, id=null", GeneratedRepo.class, new GeneratedMemo());
            AssignedMemo a = new AssignedMemo(); a.id = "m1";
            save(v, log, "직접 정한 키, 버전 없음", AssignedRepo.class, a);
            VersionedMemo b = new VersionedMemo(); b.id = "m1";
            save(v, log, "직접 정한 키, version=null", VersionedRepo.class, b);
            PersistableMemo c = new PersistableMemo(); c.id = "m1";
            save(v, log, "Persistable, isNew=true", PersistableRepo.class, c);
            PrimitiveVersionMemo d = new PrimitiveVersionMemo(); d.id = "m1";
            save(v, log, "직접 정한 키, int 버전", PrimitiveRepo.class, d);
        }
        log.save();
    }

    private <T> void save(Variant v, Observation log, String name, Class<? extends JpaRepository<T, ?>> type, T entity) {
        SqlTrace.clear();
        boolean same = v.call(em -> {
            JpaRepository<T, ?> repo = new JpaRepositoryFactory(em).getRepository(type);
            return repo.save(entity) == entity;
        });
        log.line("%s: SELECT %d번, INSERT %d번, 넘긴 객체를 그대로 돌려줬나 %s → %s", name,
                SqlTrace.count("select"), SqlTrace.count("insert"), same, same ? "persist" : "merge");
    }

    @Test @DisplayName("이미 있는 행인데 version이 null이면 새것으로 오해한다")
    void nullVersionOnExistingRow() {
        Observation log = Observation.start("05-null-version");
        try (Variant v = Variant.of(VersionedMemo.class)) {
            // #region null-version
            v.run(em -> {
                VersionedMemo m = new VersionedMemo();
                m.id = "m1";
                m.text = "처음";
                em.persist(m);
            });

            // 화면에서 받은 값으로 만들었는데 version을 빠뜨렸어요
            VersionedMemo fromForm = new VersionedMemo();
            fromForm.id = "m1"; fromForm.text = "수정";
            SqlTrace.clear();
            assertThatThrownBy(() -> v.run(em ->
                    new JpaRepositoryFactory(em).getRepository(VersionedRepo.class)
                            .save(fromForm)))
                    .satisfies(e -> log.line("version=null인 채 save: %s",
                            e.getClass().getSimpleName()));
            // #endregion
            log.sql().line("").line("DB의 내용 = %s", v.check(String.class, "select text from VersionedMemo where id = 'm1'"));

            v.jdbc.update("delete from VersionedMemo");
            VersionedMemo stale = new VersionedMemo();
            stale.id = "m1"; stale.text = "수정"; stale.version = 0;
            SqlTrace.clear();
            assertThatThrownBy(() -> v.run(em ->
                    new JpaRepositoryFactory(em).getRepository(VersionedRepo.class).save(stale)))
                    .satisfies(e -> log.line("").line("이미 지워진 행을 version=0으로 save: %s", e.getClass().getSimpleName()));
            log.sql();
        }
        log.save();
    }
}
