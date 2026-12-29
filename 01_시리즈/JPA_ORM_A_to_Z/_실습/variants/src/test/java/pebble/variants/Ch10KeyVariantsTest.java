package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 10장. @IdClass, record 키, 엔티티의 equals */
class Ch10KeyVariantsTest {

    // #region id-class
    // 3.2부터 record도 키 클래스가 될 수 있어요
    record ZoneKey(String tenantId, String zoneId) {}

    @Entity(name = "ZoneA") @IdClass(ZoneKey.class) static class ZoneWithIdClass {
        @Id String tenantId;   // 키 필드가 엔티티에 펼쳐져 있어요
        @Id String zoneId;
        String name;
    }
    // #endregion

    // #region embedded-id
    @Embeddable record ZonePk(String tenantId, String zoneId) {}

    @Entity(name = "ZoneB") static class ZoneWithEmbeddedId {
        @EmbeddedId ZonePk id;   // 키가 객체 하나로 묶여 있어요
        String name;
    }
    // #endregion

    @Test @DisplayName("IdClass와 EmbeddedId의 JPQL 경로")
    void twoStyles() {
        Observation log = Observation.start("10-styles");
        try (Variant v = Variant.of(ZoneWithIdClass.class, ZoneWithEmbeddedId.class)) {
            v.run(em -> {
                ZoneWithIdClass a = new ZoneWithIdClass(); a.tenantId = "A"; a.zoneId = "Z1"; a.name = "강변"; em.persist(a);
                ZoneWithEmbeddedId b = new ZoneWithEmbeddedId(); b.id = new ZonePk("A", "Z1"); b.name = "강변"; em.persist(b);
            });
            v.run(em -> {
                // #region paths
                String one = em.createQuery("select z.name from ZoneA z "
                        + "where z.tenantId = 'A' and z.zoneId = 'Z1'", String.class)
                        .getSingleResult();
                String two = em.createQuery("select z.name from ZoneB z "
                        + "where z.id.tenantId = 'A' and z.id.zoneId = 'Z1'",
                        String.class).getSingleResult();
                ZoneWithIdClass byKey = em.find(ZoneWithIdClass.class,
                        new ZoneKey("A", "Z1"));
                // #endregion
                log.line("@IdClass %s, @EmbeddedId %s, record 키로 find %s", one, two, byKey.name);
            });
        }
        log.save();
    }

    // #region bad-equals
    @Entity(name = "BadTag") static class BadTag {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
        @Override public boolean equals(Object o) {
            return o != null && getClass() == o.getClass()
                    && Objects.equals(id, ((BadTag) o).id);
        }
        // 저장하면 값이 바뀌어요
        @Override public int hashCode() {
            return Objects.hash(id);
        }
    }
    // #endregion

    // #region good-equals
    @Entity(name = "GoodTag") static class GoodTag {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
        Long getId() { return id; }
        @Override public boolean equals(Object o) {
            return this == o || o instanceof GoodTag other && id != null
                    && id.equals(other.getId());
        }
        // 저장해도 바뀌지 않아요
        @Override public int hashCode() {
            return GoodTag.class.hashCode();
        }
    }
    // #endregion

    @Test @DisplayName("저장하면서 hashCode가 바뀌면 Set에서 잃어버린다")
    void hashCodeChanges() {
        Observation log = Observation.start("10-equals");
        try (Variant v = Variant.of(BadTag.class, GoodTag.class)) {
            // #region set
            Set<Object> set = new HashSet<>();
            BadTag bad = new BadTag();
            GoodTag good = new GoodTag();
            set.add(bad);
            set.add(good);
            v.run(em -> { em.persist(bad); em.persist(good); });     // 여기서 id가 생겨요
            log.line("저장한 뒤 Set에 들어 있나: 잘못된 equals %s, 고친 equals %s",
                    set.contains(bad), set.contains(good));

            v.run(em -> {
                BadTag badProxy = em.getReference(BadTag.class, bad.id);
                GoodTag goodProxy = em.getReference(GoodTag.class, good.id);
                log.line("프록시와 비교하면: 잘못된 equals %s, 고친 equals %s",
                        bad.equals(badProxy), good.equals(goodProxy));
                log.line("프록시의 클래스가 BadTag인가: %s",
                        badProxy.getClass() == BadTag.class);
            });
            // #endregion
            assertThat(set.contains(bad)).isFalse();
            assertThat(set.contains(good)).isTrue();
        }
        log.save();
    }
}
