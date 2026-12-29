package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.NestedExceptionUtils;

/** 08장. 좋은 엔티티는 테이블을 그대로 복사하면 될까? */
class Ch08EntityTest {

    // --- 접근 방식 ---------------------------------------------------------------

    // #region access
    // @Id가 필드에 있어요 → 필드 접근
    @Entity(name = "FieldStop") static class FieldStop {
        @Id Long id;
        String name;
        public String getName() { return name.strip(); }        // 보여 줄 때만 다듬어요
    }

    // @Id가 getter에 있어요 → 프로퍼티 접근
    @Entity(name = "GetterStop") static class GetterStop {
        private Long id;
        private String name;
        @Id public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        // Hibernate도 이 getter로 값을 읽어요
        public String getName() {
            return name.strip();
        }
        public void setName(String name) { this.name = name; }
    }
    // #endregion

    @Test @DisplayName("프로퍼티 접근에서는 getter의 가공이 UPDATE를 만든다")
    void propertyAccessTriggersUpdate() {
        Observation log = Observation.start("08-access");
        try (Variant v = Variant.of(FieldStop.class, GetterStop.class)) {
            SqlTrace.verify(() -> v.jdbc.update("insert into FieldStop (id, name) values (1, ' 가람역 ')"));
            SqlTrace.verify(() -> v.jdbc.update("insert into GetterStop (id, name) values (1, ' 가람역 ')"));
            SqlTrace.clear();
            v.run(em -> em.find(FieldStop.class, 1L));           // 읽기만 했어요
            log.line("필드 접근:     읽기만 했는데 UPDATE %d번", SqlTrace.count("update"));
            SqlTrace.clear();
            v.run(em -> em.find(GetterStop.class, 1L));
            log.line("프로퍼티 접근: 읽기만 했는데 UPDATE %d번", SqlTrace.count("update"));
            log.sql();
        }
        log.save();
    }

    // --- 매핑 설정과 실제 DDL ------------------------------------------------------

    @Entity(name = "Shop") @Table(name = "shop") static class Shop {
        @Id Long id;
        @Column(name = "shop_name", length = 40, nullable = false) String name;
        Shop() {}
        Shop(Long id, String name) { this.id = id; this.name = name; }
    }

    @Entity(name = "WrongShop") @Table(name = "shop") static class WrongShop {
        @Id Long id;
        @Column(name = "shopname") String name;                  // 열 이름을 잘못 적었어요
    }

    @Test @DisplayName("validate는 열이 있는지와 타입만 본다")
    void validateScope() {
        Observation log = Observation.start("08-validate");
        try (Variant v = Variant.of()) {
            SqlTrace.verify(() -> { v.jdbc.execute("drop table if exists shop");
                v.jdbc.execute("create table shop (id bigint primary key, shop_name varchar(10))"); return null; });
        }
        Map<String, String> validate = Map.of("jakarta.persistence.schema-generation.database.action", "validate");
        try (Variant v = Variant.of(validate, Shop.class)) {
            log.line("표는 varchar(10)에 NULL 허용, 엔티티는 length=40에 nullable=false: 검사 통과");
            assertThatThrownBy(() -> v.run(em -> em.persist(new Shop(1L, "열 글자가 넘는 대여소 이름이에요"))))
                    .satisfies(e -> log.line("저장하면: %s", root(e)));
        }
        assertThatThrownBy(() -> Variant.of(validate, WrongShop.class).close())
                .satisfies(e -> log.line("열 이름이 틀리면 시작할 때: %s", root(e)));
        try (Variant v = Variant.of()) { v.jdbc.execute("drop table shop"); }
        log.save();
    }

    // --- 검사 시점 -----------------------------------------------------------------

    // #region checked
    @Entity(name = "Cafe") static class Cafe {
        @Id Long id;
        @NotBlank @Size(max = 10)   // Bean Validation: 저장 직전에 검사해요
        @Column(nullable = false, length = 10)      // 매핑: DDL을 만들 때 쓰는 정보예요
        String name;
        Cafe() {}
        Cafe(Long id, String name) { this.id = id; this.name = name; }
        void rename(String name) {                  // 메서드: 부르는 즉시 검사해요
            if (name == null || name.isBlank())
                throw new IllegalArgumentException("이름은 비울 수 없어요");
            this.name = name;
        }
    }
    // #endregion

    @Test @DisplayName("같은 규칙을 네 곳에서 검사하면 실패하는 시점이 다르다")
    void whenChecked() {
        Observation log = Observation.start("08-checks");
        try (Variant v = Variant.of(Map.of("jakarta.persistence.validation.mode", "callback"), Cafe.class)) {
            SqlTrace.clear();
            assertThatThrownBy(() -> new Cafe(1L, "가람").rename(" "))
                    .satisfies(e -> log.line("메서드 안:        SQL %d번, %s", SqlTrace.sqlCount(), e.getClass().getSimpleName()));
            SqlTrace.clear();
            assertThatThrownBy(() -> v.run(em -> {
                em.persist(new Cafe(1L, " "));
                log.line("Bean Validation:  persist는 통과했어요 (아직 검사 전)");
                em.flush();
            })).satisfies(e -> log.line("                    flush에서 INSERT %d번, %s", SqlTrace.count("insert"), root(e)));
        }
        try (Variant v = Variant.of(Cafe.class)) {                 // 검증을 끈 상태
            SqlTrace.clear();
            assertThatThrownBy(() -> v.run(em -> { em.persist(new Cafe(1L, null)); throw new AssertionError("persist에서 멈출 줄 알았어요"); }))
                    .satisfies(e -> log.line("매핑 nullable:    INSERT %d번, %s", SqlTrace.count("insert"), root(e)));
            SqlTrace.clear();
            assertThatThrownBy(() -> v.jdbc.update("insert into Cafe (id, name) values (1, null)"))
                    .satisfies(e -> log.line("DB 제약:          INSERT %d번, %s", SqlTrace.count("insert"), root(e)));
        }
        log.save();
    }

    // --- 기본 생성자 ----------------------------------------------------------------

    @Entity(name = "NoDefault") static class NoDefault {
        @Id Long id;
        NoDefault(Long id) { this.id = id; }                       // 인자 없는 생성자가 없어요
    }

    @Test @DisplayName("기본 생성자가 없으면 저장은 되고 조회에서 실패한다")
    void noDefaultConstructor() {
        Observation log = Observation.start("08-constructor");
        try (Variant v = Variant.of(NoDefault.class)) {
            v.run(em -> em.persist(new NoDefault(1L)));
            log.line("저장: 성공");
            assertThatThrownBy(() -> v.run(em -> em.find(NoDefault.class, 1L)))
                    .satisfies(e -> log.line("조회: %s", root(e)));
        }
        log.save();
    }

    static String root(Throwable e) {
        Throwable t = NestedExceptionUtils.getMostSpecificCause(e);
        return t.getClass().getSimpleName() + ": " + String.valueOf(t.getMessage()).lines().findFirst().orElse("");
    }
}
