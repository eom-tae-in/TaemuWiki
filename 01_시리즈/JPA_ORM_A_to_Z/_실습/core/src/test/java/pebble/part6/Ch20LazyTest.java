package pebble.part6;

import static org.assertj.core.api.Assertions.assertThat;

import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import pebble.station.Station;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 20장. 필드 하나를 읽었는데 왜 SELECT가 나갈까? */
class Ch20LazyTest extends LabTest {

    @Test @DisplayName("대신 서 있는 객체는 식별자만 알고, 다른 것을 물으면 SELECT를 보낸다")
    void proxy() {
        Observation log = Observation.start("20-proxy");
        // #region proxy
        tx.executeWithoutResult(status -> {
            Rental rental = em.find(Rental.class, new RentalId("A", "R01"));
            Station station = rental.getStation();
            log.line("꺼내기만       SELECT %d번, 읽었나 %s", SqlTrace.count("select"), Hibernate.isInitialized(station));
            log.line("   클래스는      %s", station.getClass().getSimpleName());
            log.line("식별자 %s   SELECT %d번", station.getId(), SqlTrace.count("select"));
            log.line("이름 %s    SELECT %d번, 읽었나 %s", station.getNameKo(), SqlTrace.count("select"), Hibernate.isInitialized(station));
            log.line("한 번 더 %s SELECT %d번", station.getNameKo(), SqlTrace.count("select"));
        });
        // #endregion
        log.line("").sql().save();
    }

    @Test @DisplayName("컬렉션은 가져오는 순간이 아니라 들여다보는 순간에 읽는다")
    void collection() {
        Observation log = Observation.start("20-collection");
        // #region collection
        tx.executeWithoutResult(status -> {
            Rental rental = em.find(Rental.class, new RentalId("A", "R02"));
            var attempts = rental.getAttempts();
            log.line("꺼내기만        SELECT %d번", SqlTrace.count("select"));
            log.line("size() = %d      SELECT %d번", attempts.size(), SqlTrace.count("select"));
            log.line("끝까지 순회 %d원 SELECT %d번", attempts.stream().mapToInt(p -> p.getAmountKrw()).sum(), SqlTrace.count("select"));
        });
        // #endregion
        log.line("").sql().save();
    }

    @Test @DisplayName("세션이 닫힌 뒤에는 읽어 올 길이 없다")
    void afterClose() {
        Observation log = Observation.start("20-closed");
        // #region closed
        Rental rental = tx.execute(status -> em.find(Rental.class, new RentalId("A", "R02")));     // 여기서 트랜잭션과 세션이 끝나요
        log.line("대여 번호  %s", rental.getId());
        log.line("대여소 번호 %s", rental.getStation().getId());                                    // 프록시가 이미 알아요
        log.line("대여소 이름 %s", attempt(() -> rental.getStation().getNameKo()));
        log.line("결제 건수   %s", attempt(() -> rental.getAttempts().size()));
        // #endregion
        log.line("").sql().save();
    }

    @Test @DisplayName("보려고 한 행동이 SELECT를 만든다")
    void observerEffect() {
        Observation log = Observation.start("20-observer");
        tx.executeWithoutResult(status -> {
            // #region observer
            Rental rental = em.find(Rental.class, new RentalId("A", "R02"));
            long before = SqlTrace.count("select");
            // 클래스 이름만
            String text = "대여 " + rental.getAttempts().getClass().getSimpleName();
            log.line("클래스 이름만 찍기        추가 SELECT %d번",
                    SqlTrace.count("select") - before);
            before = SqlTrace.count("select");
            // #region observer-line
            text = "결제 " + rental.getAttempts();   // 문자열로 바꾸며 전부 읽어요
            // #endregion
            log.line("컬렉션을 문자열에 붙이기  추가 SELECT %d번",
                    SqlTrace.count("select") - before);
            // #endregion
            assertThat(text).contains("PaymentAttempt");
            em.clear();
            Rental again = em.find(Rental.class, new RentalId("A", "R02"));
            before = SqlTrace.count("select");
            boolean loaded = emf.getPersistenceUnitUtil().isLoaded(again, "station") || emf.getPersistenceUnitUtil().isLoaded(again, "attempts");
            log.line("isLoaded로 확인하기       추가 SELECT %d번 (읽었나 %s)", SqlTrace.count("select") - before, loaded);
        });
        log.save();
    }

    @Test @DisplayName("미리 읽어 두는 세 가지 방법과 개수만 세기")
    void initialize() {
        Observation log = Observation.start("20-initialize");
        tx.executeWithoutResult(status -> {
            // #region initialize
            Rental rental = em.find(Rental.class, new RentalId("A", "R02"));
            Hibernate.initialize(rental.getStation());   // 의도를 드러내며 읽기
            int count = Hibernate.size(attemptsOf(rental));   // 컬렉션을 읽지 않고 개수만
            boolean loaded = emf.getPersistenceUnitUtil().isLoaded(rental, "attempts");
            // #endregion
            log.line("개수 %d, 컬렉션을 읽었나 %s", count, loaded).sql();
        });
        log.save();
    }

    /** getAttempts()는 수정할 수 없는 껍데기를 돌려줘서, 안에 든 Hibernate 컬렉션을 꺼내야 해요. */
    private java.util.Collection<?> attemptsOf(Rental rental) {
        return (java.util.Collection<?>) emf.unwrap(org.hibernate.engine.spi.SessionFactoryImplementor.class)
                .getMappingMetamodel().getEntityDescriptor(Rental.class).getPropertyValue(rental, "attempts");
    }

    static String attempt(java.util.function.Supplier<?> read) {
        try { return String.valueOf(read.get()); }
        catch (RuntimeException e) { return e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage()).lines().findFirst().orElse(""); }
    }

}
