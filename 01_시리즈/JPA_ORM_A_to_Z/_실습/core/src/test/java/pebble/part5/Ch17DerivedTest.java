package pebble.part5;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.rental.Rental;
import pebble.rental.RentalRepository;
import pebble.rental.RideState;
import pebble.station.StationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;

/** 17장. Spring Data JPA가 메서드 이름에서 만드는 쿼리는? */
class Ch17DerivedTest extends LabTest {

    @Autowired RentalRepository rentals;

    @Test @DisplayName("메서드 이름이 SQL로 바뀌는 과정")
    void derived() {
        Observation log = Observation.start("17-derived");
        log.line("저장소 객체의 실제 클래스: %s", rentals.getClass().getSimpleName().replaceAll("\\d+$", "N"));
        log.line("프록시 뒤의 구현 클래스:   %s", AopProxyUtils.getSingletonTarget(rentals).getClass().getSimpleName()).line("");
        // #region calls
        List<Rental> closed = rentals.findByIdTenantIdAndStationIdAndRideState("A",
                "S1", RideState.CLOSED);
        long count = rentals.countByIdTenantIdAndStationId("A", "S1");
        boolean riding = rentals.existsByIdTenantIdAndRiderIdAndRideState("A", "U4",
                RideState.OPEN);
        List<Rental> latest = rentals.findTop2ByIdTenantIdOrderByStartedUtcDescIdRentalIdDesc("A");
        List<Rental> byName = rentals.findByIdTenantIdAndStationNameKo("A", "도서관");
        // #endregion
        log.line("find %d건, count %d, exists %s, 최근 2건 %s, 도서관 %d건", closed.size(), count, riding,
                latest.stream().map(r -> r.getId().getRentalId()).toList(), byName.size()).sql();
        log.save();
        assertThat(closed).hasSize(4);
    }

    static final Instant FROM = Instant.parse("2026-05-17T15:00:00Z"), UNTIL = Instant.parse("2026-05-18T15:00:00Z");

    @Test @DisplayName("@Query와 사용자 정의 조각")
    void queryAndFragment() {
        Observation log = Observation.start("17-fragment");
        // #region use
        List<Rental> closed = rentals.findClosedIn("A", FROM, UNTIL,
                Sort.by("startedUtc", "id.rentalId"));
        var billed = rentals.billedByStation("A", FROM, UNTIL);
        // #endregion
        log.line("5월 18일(한국)에 시작해 반납한 대여: %s", closed.stream().map(r -> r.getId().getRentalId()).toList());
        log.line("대여소별 청구액: %s", billed);
        log.save();
        assertThat(closed).hasSize(4);
        assertThat(billed).containsEntry(new StationId("A", "S1"), 2000L).containsEntry(new StationId("A", "S2"), 500L);
    }
}
