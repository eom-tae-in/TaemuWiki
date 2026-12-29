package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Converter;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumeratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 11장. 돈과 시간, 코드값, 주소를 어떻게 옮길까? (값 타입, 코드값, 금액) */
class Ch11ValueTest {

    // --- @Embeddable ---------------------------------------------------------------

    // #region embeddable
    @Embeddable static class MutableAddress {   // 바꿀 수 있는 값 타입: 공유하면 위험해요
        String city;
        String detail;
        MutableAddress() {}
        MutableAddress(String city, String detail) {
            this.city = city;
            this.detail = detail;
        }
    }

    // 바꿀 수 없는 값 타입: 통째로 바꿔 끼워요
    @Embeddable record Address(String city, String detail) {}

    @Entity(name = "Office") static class Office {
        @Id Long id;
        @Embedded MutableAddress address;
        Office() {}
        Office(Long id, MutableAddress address) { this.id = id; this.address = address; }
    }

    @Entity(name = "Shop2") static class Shop {
        @Id Long id;
        @Embedded Address address;
        Shop() {}
        Shop(Long id, Address address) { this.id = id; this.address = address; }
    }
    // #endregion

    @Test @DisplayName("바꿀 수 있는 값 타입을 공유하면 남의 행까지 바뀐다")
    void sharedEmbeddable() {
        Observation log = Observation.start("11-shared");
        try (Variant v = Variant.of(Office.class, Shop.class)) {
            // #region shared
            v.run(em -> {
                MutableAddress same = new MutableAddress("가람시", "1층");
                em.persist(new Office(1L, same));
                em.persist(new Office(2L, same));   // 같은 객체를 함께 써요
            });
            v.run(em -> {
                Office one = em.find(Office.class, 1L);
                Office two = em.find(Office.class, 2L);
                two.address = one.address;   // 주소를 "복사"한 줄 알았어요
                one.address.detail = "2층";   // 1번만 옮기려고 했어요
                SqlTrace.clear();
            });
            // #endregion
            log.line("UPDATE %d번. 1번 = %s, 2번 = %s", SqlTrace.count("update"), detail(v, "Office", 1), detail(v, "Office", 2));
            v.run(em -> { em.persist(new Shop(1L, new Address("가람시", "1층"))); em.persist(new Shop(2L, new Address("가람시", "1층"))); });
            v.run(em -> {
                // #region replace
                Shop one = em.find(Shop.class, 1L);
                // 새 값으로 바꿔 끼워요
                one.address = new Address(one.address.city(), "2층");
                // #endregion
            });
            log.line("record로 바꾸면: 1번 = %s, 2번 = %s", detail(v, "Shop2", 1), detail(v, "Shop2", 2));
            v.run(em -> em.find(Shop.class, 1L).address = new Address(null, null));
            log.line("모든 열이 NULL인 값 타입을 다시 읽으면: %s", v.<Address>call(em -> em.find(Shop.class, 1L).address));
        }
        log.save();
    }

    private static String detail(Variant v, String table, int id) {
        return v.check(String.class, "select detail from " + table + " where id = " + id);
    }

    // --- 값 타입 컬렉션 ----------------------------------------------------------------

    // #region element-collection
    @Entity(name = "Bag1") static class WithList {
        @Id Long id;
        @ElementCollection List<String> tags = new ArrayList<>();   // 순서 열이 없는 List
    }

    @Entity(name = "Set1") static class WithSet {
        @Id Long id;
        @ElementCollection Set<String> tags = new HashSet<>();
    }
    // #endregion

    @Test @DisplayName("값 하나를 지웠는데 전부 지우고 다시 넣는다")
    void elementCollection() {
        Observation log = Observation.start("11-collection");
        try (Variant v = Variant.of(WithList.class, WithSet.class)) {
            v.run(em -> {
                WithList a = new WithList(); a.id = 1L; a.tags.addAll(List.of("역", "야간", "실내")); em.persist(a);
                WithSet b = new WithSet(); b.id = 1L; b.tags.addAll(List.of("역", "야간", "실내")); em.persist(b);
            });
            SqlTrace.clear();
            v.run(em -> { WithList a = em.find(WithList.class, 1L); a.tags.size(); SqlTrace.clear(); a.tags.remove("야간"); });
            log.line("List에서 하나를 뺐을 때").sql();
            SqlTrace.clear();
            v.run(em -> { WithSet b = em.find(WithSet.class, 1L); b.tags.size(); SqlTrace.clear(); b.tags.remove("야간"); });
            log.line("").line("Set에서 하나를 뺐을 때").sql();
        }
        log.save();
    }

    // --- enum과 코드값 ----------------------------------------------------------------

    // #region enum
    enum PlanV1 { SINGLE, MONTHLY }                // 처음 배포한 enum
    enum PlanV2 { SINGLE, WEEKLY, MONTHLY }        // 나중에 가운데에 하나를 끼웠어요

    @Entity(name = "PassV1") @Table(name = "pass") static class PassV1 {
        @Id Long id;
        @Enumerated(EnumType.ORDINAL) PlanV1 byOrder;
        @Enumerated(EnumType.STRING) @Column(length = 10) PlanV1 byName;
    }

    @Entity(name = "PassV2") @Table(name = "pass") static class PassV2 {
        @Id Long id;
        @Enumerated(EnumType.ORDINAL) PlanV2 byOrder;
        @Enumerated(EnumType.STRING) @Column(length = 10) PlanV2 byName;
    }
    // #endregion

    @Test @DisplayName("ORDINAL로 저장한 뒤 상수를 끼워 넣으면 뜻이 바뀐다")
    void enumOrdinal() {
        Observation log = Observation.start("11-enum");
        var keep = Map.of("jakarta.persistence.schema-generation.database.action", "none");
        SqlTrace.clear();
        try (Variant v1 = Variant.of(PassV1.class)) {
            log.line("만들어진 표: %s", SqlTrace.events().stream().filter(e -> e.kind.equals("create")).findFirst().orElseThrow().sql);
            v1.run(em -> { PassV1 p = new PassV1(); p.id = 1L; p.byOrder = PlanV1.MONTHLY; p.byName = PlanV1.MONTHLY; em.persist(p); });
            log.line("저장한 값: 순서 열 %s, 이름 열 %s", v1.check(String.class, "select byOrder from pass"), v1.check(String.class, "select byName from pass"));
            try (Variant v2 = Variant.of(keep, PassV2.class)) {
                PassV2 read = v2.call(em -> em.find(PassV2.class, 1L));
                log.line("상수를 끼운 뒤 다시 읽으면: 순서로 저장한 값 %s, 이름으로 저장한 값 %s", read.byOrder, read.byName);
                assertThat(read.byOrder).isEqualTo(PlanV2.WEEKLY);
                assertThatThrownBy(() -> v2.run(em -> { PassV2 p = new PassV2(); p.id = 2L; p.byName = PlanV2.WEEKLY; em.persist(p); }))
                        .satisfies(e -> log.line("새 상수 WEEKLY를 이름으로 저장하면: %s", Ch08EntityTest.root(e)));
            }
        }
        log.save();
    }

    // #region converter
    enum Plan {
        SINGLE("S"), MONTHLY("M"), UNKNOWN("?");
        final String code;
        Plan(String code) { this.code = code; }
    }

    @Converter
    static class PlanConverter implements AttributeConverter<Plan, String> {
        @Override public String convertToDatabaseColumn(Plan plan) {
            // 여기서 예외를 던지면 안 돼요. 아래에서 설명해요
            return plan == null ? null : plan.code;
        }
        @Override public Plan convertToEntityAttribute(String code) {
            if (code == null) return null;
            for (Plan p : Plan.values()) if (p.code.equals(code)) return p;
            // 모르는 코드 하나 때문에 목록 전체가 실패하지 않게 해요
            return Plan.UNKNOWN;
        }
    }

    @Entity(name = "Ticket") static class Ticket {
        @Id Long id;
        @Convert(converter = PlanConverter.class) @Column(length = 1) Plan plan;
        @Enumerated(EnumType.STRING) @Column(length = 10) PlanV1 raw;
    }
    // #endregion

    @Test @DisplayName("외부 코드값은 변환기로 옮긴다")
    void converter() {
        Observation log = Observation.start("11-converter");
        SqlTrace.clear();
        try (Variant v = Variant.of(Ticket.class)) {
            log.line("Hibernate가 만든 표: %s", SqlTrace.events().stream().filter(e -> e.kind.equals("create")).findFirst().orElseThrow().sql);
            SqlTrace.verify(() -> { v.jdbc.execute("drop table Ticket");              // CHECK가 없는 표로 바꿔요
                v.jdbc.execute("create table Ticket (id bigint primary key, plan varchar(1), raw varchar(10))"); return null; });
            v.run(em -> { Ticket t = new Ticket(); t.id = 1L; t.plan = Plan.MONTHLY; em.persist(t); });
            log.line("DB에 저장된 값: %s", v.check(String.class, "select plan from Ticket where id = 1"));
            Long count = v.call(em -> em.createQuery("select count(t) from Ticket t where t.plan = :p", Long.class)
                    .setParameter("p", Plan.MONTHLY).getSingleResult());
            log.line("JPQL 파라미터도 변환된다: MONTHLY %d건", count);
            SqlTrace.verify(() -> v.jdbc.update("insert into Ticket (id, plan) values (2, 'W')"));
            log.line("모르는 코드 W를 변환기로 읽으면: %s", v.<Plan>call(em -> em.find(Ticket.class, 2L).plan));
            SqlTrace.verify(() -> v.jdbc.update("insert into Ticket (id, raw) values (3, 'WEEKLY')"));
            assertThatThrownBy(() -> v.call(em -> em.find(Ticket.class, 3L)))
                    .satisfies(e -> log.line("모르는 이름 WEEKLY를 @Enumerated로 읽으면: %s", Ch08EntityTest.root(e)));
        }
        log.save();
    }

    // #region enumerated-value
    enum Channel {
        APP("A"), KIOSK("K");
        @EnumeratedValue final String code;   // 3.2부터: 이 필드의 값을 DB에 저장해요
        Channel(String code) { this.code = code; }
    }
    // #endregion

    @Entity(name = "Sale") static class Sale {
        @Id Long id;
        @Enumerated(EnumType.STRING) @Column(length = 1) Channel channel;
    }

    @Test @DisplayName("코드만 다르면 @EnumeratedValue로 충분하다")
    void enumeratedValue() {
        Observation log = Observation.start("11-enumerated-value");
        SqlTrace.clear();
        try (Variant v = Variant.of(Sale.class)) {
            log.line("만들어진 표: %s", SqlTrace.events().stream().filter(e -> e.kind.equals("create")).findFirst().orElseThrow().sql);
            v.run(em -> { Sale s = new Sale(); s.id = 1L; s.channel = Channel.KIOSK; em.persist(s); });
            log.line("DB에 저장된 값: %s, 다시 읽은 값: %s", v.check(String.class, "select channel from Sale where id = 1"),
                    v.<Channel>call(em -> em.find(Sale.class, 1L).channel));
        }
        log.save();
    }

    enum Grade { GOLD, NONE }

    @Converter
    static class ThrowingConverter implements AttributeConverter<Grade, String> {
        @Override public String convertToDatabaseColumn(Grade g) {
            if (g == Grade.NONE) throw new IllegalArgumentException("NONE은 저장하지 않아요");
            return g == null ? null : g.name();
        }
        @Override public Grade convertToEntityAttribute(String s) { return s == null ? null : Grade.valueOf(s); }
    }

    @Entity(name = "Member1") static class WithThrowingConverter {
        @Id Long id;
        @Convert(converter = ThrowingConverter.class) Grade grade;
    }

    @Test @DisplayName("변환기가 어떤 상수에서 예외를 던지면 시작부터 실패한다")
    void throwingConverter() {
        Observation log = Observation.start("11-converter-throw");
        assertThatThrownBy(() -> Variant.of(WithThrowingConverter.class).close())
                .satisfies(e -> log.line("저장한 적도 없는데 시작할 때: %s", e.getMessage()));
        log.save();
    }

    // --- NULL과 0, 소수 ----------------------------------------------------------------

    @Entity(name = "FeeBox") static class PrimitiveFee {
        @Id Long id;
        int fee;                                              // null을 담을 수 없어요
    }

    @Entity(name = "Rate") static class Rate {
        @Id Long id;
        @Column(precision = 10, scale = 2) BigDecimal amount;
    }

    @Test @DisplayName("기본형 필드는 NULL을 담지 못한다")
    void primitiveNull() {
        Observation log = Observation.start("11-primitive");
        try (Variant v = Variant.of(PrimitiveFee.class)) {
            SqlTrace.verify(() -> { v.jdbc.execute("drop table FeeBox"); v.jdbc.execute("create table FeeBox (id bigint primary key, fee integer)");
                return v.jdbc.update("insert into FeeBox (id, fee) values (1, null)"); });
            assertThatThrownBy(() -> v.call(em -> em.find(PrimitiveFee.class, 1L)))
                    .satisfies(e -> log.line("NULL 요금을 int 필드로 읽으면: %s: %s", e.getClass().getSimpleName(), e.getMessage().replaceAll("pebble[.\\w$]*[$]", "")));
        }
        log.save();
    }

    @Test @DisplayName("BigDecimal은 자릿수가 다르면 equals가 false다")
    void bigDecimal() {
        Observation log = Observation.start("11-decimal");
        try (Variant v = Variant.of(Rate.class)) {
            // #region decimal
            v.run(em -> {
                Rate r = new Rate();
                r.id = 1L;
                r.amount = new BigDecimal("1000");
                em.persist(r);
            });
            v.run(em -> {
                Rate r = em.find(Rate.class, 1L);
                BigDecimal won = new BigDecimal("1000");
                log.line("저장한 값 1000, 읽은 값 %s: equals %s, compareTo %d",
                        r.amount, r.amount.equals(won), r.amount.compareTo(won));
                SqlTrace.clear();
                r.amount = won;   // 크기는 같고 자릿수만 달라요
            });
            // #endregion
            log.line("1000.00 자리에 1000을 넣었을 때 UPDATE %d번", SqlTrace.count("update"));
            v.run(em -> { Rate r = new Rate(); r.id = 2L; r.amount = new BigDecimal("12.345"); em.persist(r); });
            log.line("소수 둘째 자리 열에 12.345를 저장하고 읽으면: %s", v.<BigDecimal>call(em -> em.find(Rate.class, 2L).amount));
        }
        log.save();
    }
}
