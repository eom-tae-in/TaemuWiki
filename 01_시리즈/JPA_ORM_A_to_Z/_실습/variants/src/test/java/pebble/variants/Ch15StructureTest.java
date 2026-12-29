package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 15장. 일대일·다대다·상속을 언제 다른 구조로 바꿀까? */
class Ch15StructureTest {

    // #region one-to-one
    @Entity(name = "Rider") static class Rider {
        @Id Long id;
        // 외래키가 없는 쪽
        @OneToOne(mappedBy = "rider", fetch = FetchType.LAZY) License license;
        Rider() {}
        Rider(Long id) { this.id = id; }
    }

    @Entity(name = "License") static class License {
        @Id Long id;   // 이용자의 id를 그대로 써요
        @MapsId @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "rider_id")
        Rider rider;   // 기본키이면서 외래키
        String number;
        License() {}
        License(Rider rider, String number) { this.rider = rider; this.number = number; }
    }
    // #endregion

    @Test @DisplayName("외래키가 없는 쪽의 일대일은 LAZY여도 바로 SELECT한다")
    void oneToOne() {
        Observation log = Observation.start("15-one-to-one");
        SqlTrace.clear();
        try (Variant v = Variant.of(Rider.class, License.class)) {
            SqlTrace.events().stream().filter(e -> e.sql != null && (e.kind.equals("create") || e.sql.contains("add constraint"))).forEach(e -> log.line("%s", e.sql));
            v.run(em -> { for (long i = 1; i <= 3; i++) { Rider r = new Rider(i); em.persist(r); if (i < 3) em.persist(new License(r, "L-" + i)); } });
            SqlTrace.clear();
            v.run(em -> em.createQuery("select r from Rider r", Rider.class).getResultList());
            log.line("").line("이용자 3명만 읽었는데 SELECT %d번", SqlTrace.count("select")).sql();
            SqlTrace.clear();
            v.run(em -> em.createQuery("select l from License l", License.class).getResultList());
            log.line("").line("반대로 면허 2건을 읽으면 SELECT %d번", SqlTrace.count("select"));
        }
        log.save();
    }

    // #region many-to-many
    @Entity(name = "Coupon") static class Coupon {
        @Id Long id;
        Coupon() {} Coupon(Long id) { this.id = id; }
    }

    @Entity(name = "RiderBag") static class RiderWithList {
        @Id Long id;
        @ManyToMany List<Coupon> coupons = new ArrayList<>();
    }

    @Entity(name = "RiderSet") static class RiderWithSet {
        @Id Long id;
        @ManyToMany Set<Coupon> coupons = new HashSet<>();
    }
    // #endregion

    // #region link-entity
    @Embeddable record IssuedPk(@Column(name = "rider_id") Long riderId,
            @Column(name = "coupon_id") Long couponId) {}

    @Entity(name = "IssuedCoupon") static class IssuedCoupon {   // 연결 자체가 엔티티예요
        @EmbeddedId IssuedPk id;
        @MapsId("riderId") @ManyToOne(fetch = FetchType.LAZY) Rider rider;
        @MapsId("couponId") @ManyToOne(fetch = FetchType.LAZY) Coupon coupon;
        Instant usedAt;   // 관계에 속성이 생겼어요
        IssuedCoupon() {}
        IssuedCoupon(Rider rider, Coupon coupon) {
            this.id = new IssuedPk(rider.id, coupon.id);
            this.rider = rider;
            this.coupon = coupon;
        }
    }
    // #endregion

    @Test @DisplayName("다대다는 연결 표를 직접 다룰 수 없다")
    void manyToMany() {
        Observation log = Observation.start("15-many-to-many");
        SqlTrace.clear();
        try (Variant v = Variant.of(Coupon.class, RiderWithList.class, RiderWithSet.class, Rider.class, License.class, IssuedCoupon.class)) {
            SqlTrace.events().stream().filter(e -> e.kind.equals("create") && (e.sql.contains("RiderBag_Coupon") || e.sql.contains("IssuedCoupon"))).forEach(e -> log.line("%s", e.sql));
            v.run(em -> {
                RiderWithList a = new RiderWithList(); a.id = 1L; RiderWithSet b = new RiderWithSet(); b.id = 1L;
                Rider r = new Rider(1L); em.persist(r);
                for (long i = 1; i <= 3; i++) { Coupon c = new Coupon(i); em.persist(c); a.coupons.add(c); b.coupons.add(c); em.persist(new IssuedCoupon(r, c)); }
                em.persist(a); em.persist(b);
            });
            v.run(em -> { RiderWithList a = em.find(RiderWithList.class, 1L); a.coupons.size(); SqlTrace.clear(); a.coupons.removeFirst(); });
            log.line("").line("List로 만든 다대다에서 쿠폰 하나를 빼면: DELETE %d번, INSERT %d번", SqlTrace.count("delete"), SqlTrace.count("insert"));
            v.run(em -> { RiderWithSet a = em.find(RiderWithSet.class, 1L); a.coupons.size(); SqlTrace.clear(); a.coupons.remove(a.coupons.iterator().next()); });
            log.line("Set으로 만든 다대다에서 쿠폰 하나를 빼면:  DELETE %d번, INSERT %d번", SqlTrace.count("delete"), SqlTrace.count("insert"));
            SqlTrace.clear();
            v.run(em -> em.find(IssuedCoupon.class, new IssuedPk(1L, 2L)).usedAt = Instant.parse("2026-06-01T00:00:00Z"));
            log.line("").line("연결 엔티티에 사용 시각을 기록하면").sql();
        }
        log.save();
    }

    // --- 상속 ----------------------------------------------------------------------

    // #region inheritance
    @Entity(name = "Pass") @Inheritance(strategy = InheritanceType.SINGLE_TABLE) @DiscriminatorColumn(name = "kind", length = 10)
    static abstract class Pass { @Id Long id; int price; }
    @Entity(name = "SinglePass") static class SinglePass extends Pass { Integer minutes; }
    @Entity(name = "MonthPass") static class MonthPass extends Pass { Integer days; }
    // #endregion

    @Entity(name = "JPass") @Inheritance(strategy = InheritanceType.JOINED) static abstract class JPass { @Id Long id; int price; }
    @Entity(name = "JSingle") static class JSingle extends JPass { Integer minutes; }
    @Entity(name = "JMonth") static class JMonth extends JPass { Integer days; }

    @Entity(name = "TPass") @Inheritance(strategy = InheritanceType.TABLE_PER_CLASS) static abstract class TPass { @Id Long id; int price; }
    @Entity(name = "TSingle") static class TSingle extends TPass { Integer minutes; }
    @Entity(name = "TMonth") static class TMonth extends TPass { Integer days; }

    @Test @DisplayName("상속 전략마다 표와 조회 SQL이 다르다")
    void inheritance() {
        Observation log = Observation.start("15-inheritance");
        inherit(log, "SINGLE_TABLE", "Pass", new SinglePass(), Pass.class, SinglePass.class, MonthPass.class);
        inherit(log, "JOINED", "JPass", new JSingle(), JPass.class, JSingle.class, JMonth.class);
        inherit(log, "TABLE_PER_CLASS", "TPass", new TSingle(), TPass.class, TSingle.class, TMonth.class);
        log.save();
    }

    private void inherit(Observation log, String name, String root, Object row, Class<?>... types) {
        SqlTrace.clear();
        try (Variant v = Variant.of(types)) {
            log.line("■ %s", name);
            SqlTrace.events().stream().filter(e -> e.kind.equals("create")).forEach(e -> log.line("  %s", e.sql));
            if (row instanceof Pass p) p.id = 1L; else if (row instanceof JPass p) p.id = 1L; else ((TPass) row).id = 1L;
            SqlTrace.clear();
            v.run(em -> em.persist(row));
            log.line("  저장: INSERT %d번", SqlTrace.count("insert"));
            SqlTrace.clear();
            v.run(em -> em.createQuery("select p from " + root + " p where p.price >= 0").getResultList());
            log.line("  부모 타입으로 조회:").sql().line("");
        }
    }

    // #region mapped-superclass
    @MappedSuperclass static abstract class Audited {   // 표가 없어요. 필드만 물려줘요
        Instant createdAt;
    }

    @Entity(name = "Notice") static class Notice extends Audited { @Id Long id; }
    // #endregion

    @Test @DisplayName("MappedSuperclass는 필드만 물려주고 조회 대상이 되지 못한다")
    void mappedSuperclass() {
        Observation log = Observation.start("15-mapped-superclass");
        SqlTrace.clear();
        try (Variant v = Variant.of(Audited.class, Notice.class)) {
            log.line("%s", SqlTrace.events().stream().filter(e -> e.kind.equals("create")).findFirst().orElseThrow().sql);
            try {
                int n = v.call(em -> em.createQuery("select a from Audited a").getResultList().size());
                log.line("부모 이름으로 조회: %d건", n);
            } catch (RuntimeException e) {
                log.line("부모 이름으로 조회: %s", Ch08EntityTest.root(e));
            }
        }
        log.save();
    }
}
