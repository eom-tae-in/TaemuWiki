package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 11장. 시간, 큰 글, JSON */
class Ch11TimeTest {

    static final ZoneId KST = ZoneId.of("Asia/Seoul");

    // #region times
    @Entity(name = "Visit") static class Visit {
        @Id Long id;
        Instant at;   // 지구 어디서나 같은 한 순간
        LocalDateTime wall;   // 벽시계에 적힌 글자. 어느 지역인지는 몰라요
        @Column(secondPrecision = 0) Instant rounded;         // 초까지만 저장하는 열
    }
    // #endregion

    private static final String RAW = "select cast(at as char(26)) from Visit where id = ";

    @Test @DisplayName("Instant와 LocalDateTime이 DB에 남기는 것")
    void instantAndLocal() {
        Observation log = Observation.start("11-time");
        SqlTrace.clear();
        try (Variant v = Variant.of(Visit.class)) {
            log.line("서버(JVM)의 시간대: %s", TimeZone.getDefault().getID());
            log.line("만들어진 표: %s", SqlTrace.events().stream().filter(e -> e.kind.equals("create")).findFirst().orElseThrow().sql);
            Instant moment = Instant.parse("2026-06-30T14:59:59Z");
            v.run(em -> { Visit x = new Visit(); x.id = 1L; x.at = moment; x.wall = LocalDateTime.ofInstant(moment, KST); em.persist(x); });
            log.line("넣은 값: at = %s, wall = %s", moment, LocalDateTime.ofInstant(moment, KST));
            log.line("DB에 남은 글자: at = %s, wall = %s", v.check(String.class, RAW + 1),
                    v.check(String.class, "select cast(wall as char(26)) from Visit where id = 1"));
            Visit read = v.call(em -> em.find(Visit.class, 1L));
            log.line("다시 읽은 값: at = %s, wall = %s", read.at, read.wall);
            assertThat(read.at).isEqualTo(moment);
        }
        log.save();
    }

    @Test @DisplayName("jdbc.time_zone이 다른 서버와 섞이면 LocalDateTime만 어긋난다")
    void timeZoneSetting() {
        Observation log = Observation.start("11-zone");
        Instant moment = Instant.parse("2026-06-30T14:59:59Z");
        LocalDateTime wall = LocalDateTime.parse("2026-06-30T23:59:59");
        try (Variant utc = Variant.of(Visit.class)) {                           // hibernate.jdbc.time_zone = UTC
            utc.run(em -> { Visit x = new Visit(); x.id = 1L; x.at = moment; x.wall = wall; em.persist(x); });
            Map<String, Object> other = new HashMap<>();
            other.put("hibernate.jdbc.time_zone", "Asia/Seoul");                // 설정이 다른 서버
            other.put("jakarta.persistence.schema-generation.database.action", "none");
            try (Variant seoul = Variant.of(other, Visit.class)) {
                Visit read = seoul.call(em -> em.find(Visit.class, 1L));
                log.line("저장한 값:          Instant %s, LocalDateTime %s", moment, wall);
                log.line("설정이 다른 서버:   Instant %s, LocalDateTime %s", read.at, read.wall);
                assertThat(read.at).isEqualTo(moment);
                assertThat(read.wall).isNotEqualTo(wall);
            }
        }
        log.save();
    }

    @Test @DisplayName("초까지만 저장하는 열은 자정 직전을 다음 날로 넘긴다")
    void rounding() {
        Observation log = Observation.start("11-rounding");
        try (Variant v = Variant.of(Visit.class)) {
            // #region rounding
            // 한국 6월 30일 23:59:59.7
            Instant justBeforeMidnight = Instant.parse("2026-06-30T14:59:59.700Z");
            v.run(em -> {
                Visit x = new Visit();
                x.id = 1L;
                x.at = justBeforeMidnight;
                x.rounded = justBeforeMidnight;
                em.persist(x);
            });
            Visit read = v.call(em -> em.find(Visit.class, 1L));
            log.line("소수점 6자리 열: %s → 한국 날짜 %s", read.at,
                    read.at.atZone(KST).toLocalDate());
            log.line("초까지만 저장: %s → 한국 날짜 %s", read.rounded,
                    read.rounded.atZone(KST).toLocalDate());
            // #endregion
        }
        log.save();
    }

    // #region lob-json
    @Entity(name = "Note") static class Note {
        @Id Long id;
        String title;                                         // 길이를 안 정하면 255
        @Column(length = 5000) String body;
        @Lob String article;
        // Hibernate 기능이에요
        @JdbcTypeCode(SqlTypes.JSON) Map<String, Object> options;
    }
    // #endregion

    @Test @DisplayName("큰 글과 JSON은 DB마다 다른 타입이 된다")
    void lobAndJson() {
        Observation log = Observation.start("11-json");
        SqlTrace.clear();
        try (Variant v = Variant.of(Note.class)) {
            log.line("만들어진 표: %s", SqlTrace.events().stream().filter(e -> e.kind.equals("create")).findFirst().orElseThrow().sql);
            v.run(em -> { Note n = new Note(); n.id = 1L; n.options = new HashMap<>(Map.of("helmet", true, "seat", 3)); em.persist(n); });
            SqlTrace.clear();
            v.run(em -> em.find(Note.class, 1L).options.put("seat", 4));
            log.line("값 하나를 바꿨을 때").sql();
        }
        log.save();
    }
}
