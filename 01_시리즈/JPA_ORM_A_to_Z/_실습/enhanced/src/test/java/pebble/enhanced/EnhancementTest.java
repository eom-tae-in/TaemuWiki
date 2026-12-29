package pebble.enhanced;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.Hibernate;
import org.hibernate.engine.spi.SelfDirtinessTracker;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 06장, 20장. 바이트코드 향상을 켠 엔티티는 무엇이 다를까? */
class EnhancementTest {

    @Test @DisplayName("향상된 엔티티는 바뀐 필드를 스스로 기억한다")
    void dirtyTracking() {
        Observation log = Observation.start("06-enhanced");
        try (Variant v = Variant.of(Manual.class)) {
            v.run(em -> em.persist(new Manual(1L, "브레이크", "아주 긴 본문")));
            // #region tracking
            v.run(em -> {
                Manual manual = em.find(Manual.class, 1L);
                // 향상이 끼워 넣은 인터페이스
                SelfDirtinessTracker tracker = (SelfDirtinessTracker) manual;
                log.line("처음:           바뀐 필드 %s",
                        Arrays.toString(tracker.$$_hibernate_getDirtyAttributes()));
                manual.retitle("브레이크 점검");
                log.line("retitle 뒤:     바뀐 필드 %s",
                        Arrays.toString(tracker.$$_hibernate_getDirtyAttributes()));
            });
            // #endregion
        }
        log.save();
    }

    @Test @DisplayName("필드 하나만 미뤄 읽는다")
    void lazyBasic() {
        Observation log = Observation.start("20-lazy-basic");
        try (Variant v = Variant.of(Manual.class)) {
            v.run(em -> em.persist(new Manual(1L, "브레이크", "아주 긴 본문")));
            SqlTrace.clear();
            v.run(em -> {
                Manual manual = em.find(Manual.class, 1L);
                log.line("find 뒤   본문을 읽었나 %s, 진짜 클래스인가 %s",
                        Hibernate.isPropertyInitialized(manual, "body"), manual.getClass() == Manual.class);
                log.line("제목 = %s, SELECT %d번", manual.getTitle(), SqlTrace.count("select"));
                log.line("본문 = %s, SELECT %d번", manual.getBody(), SqlTrace.count("select"));
                assertThat(SqlTrace.count("select")).isEqualTo(2);
            });
            log.line("").sql();
        }
        log.save();
    }

    @Test @DisplayName("향상된 연관은 하위 클래스가 아니라 비어 있는 진짜 클래스다")
    void lazyReference() {
        Observation log = Observation.start("20-enhanced-reference");
        try (Variant v = Variant.of(Manual.class, Repair.class)) {
            v.run(em -> { Manual m = new Manual(1L, "브레이크", "아주 긴 본문"); em.persist(m); em.persist(new Repair(1L, m)); });
            SqlTrace.clear();
            v.run(em -> {
                Manual manual = em.find(Repair.class, 1L).getManual();
                log.line("클래스 %s, 읽었나 %s, SELECT %d번", manual.getClass().getSimpleName(), Hibernate.isInitialized(manual), SqlTrace.count("select"));
                boolean same = new Manual(9L, "브레이크", "").sameTitle(manual);           // 읽지 않은 상대의 필드를 직접 읽어요
                log.line("상대의 필드를 직접 비교 %s, SELECT %d번", same, SqlTrace.count("select"));
                assertThat(manual.getClass()).isEqualTo(Manual.class);
            });
            log.line("").sql();
        }
        log.save();
    }
}
