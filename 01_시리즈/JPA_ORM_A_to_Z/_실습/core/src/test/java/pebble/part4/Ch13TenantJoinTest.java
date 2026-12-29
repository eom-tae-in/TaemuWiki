package pebble.part4;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import pebble.station.Station;
import pebble.station.StationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.NestedExceptionUtils;

/** 13장. 지역을 빠뜨린 조인과, 쓰기 필드와 읽기 참조의 동기화 */
class Ch13TenantJoinTest extends LabTest {

    @Test @DisplayName("지역을 빠뜨린 조인은 행을 부풀린다")
    void joinWithoutTenant() {
        Observation log = Observation.start("13-join");
        // #region wrong-join
        String wrong = """
                select r.rental_id, s.name_ko from rental r
                join station s on s.station_id = r.station_id
                where r.tenant_id = 'A' order by r.rental_id, s.name_ko""";
        String right = """
                select r.rental_id, s.name_ko from rental r
                join station s on s.tenant_id = r.tenant_id
                and s.station_id = r.station_id
                where r.tenant_id = 'A' order by r.rental_id""";
        // #endregion
        List<Map<String, Object>> bad = SqlTrace.verify(() -> jdbc.queryForList(wrong));
        List<Map<String, Object>> good = SqlTrace.verify(() -> jdbc.queryForList(right));
        log.line("A 지역 대여는 7건이에요");
        log.line("station_id만으로 조인: %d행, 그중 강변으로 나온 것 %d행", bad.size(), bad.stream().filter(r -> r.get("name_ko").equals("강변")).count());
        log.line("두 열로 조인:          %d행", good.size());
        // #region jpql-join
        List<Object[]> jpql = tx.execute(status -> em.createQuery(
                "select r.id.rentalId, s.nameKo from Rental r join r.station s "
                        + "where r.id.tenantId = 'A'", Object[].class).getResultList());
        // #endregion
        log.line("연관으로 조인한 JPQL:  %d행", jpql.size()).sql();
        log.save();
        assertThat(bad).hasSize(11);
        assertThat(good).hasSize(7);
    }

    @Test @DisplayName("쓰기 필드와 읽기 참조를 따로 바꾸면 어긋난다")
    void outOfSync() throws Exception {
        Observation log = Observation.start("13-sync");
        var stationId = Rental.class.getDeclaredField("stationId");
        stationId.setAccessible(true);                                   // 실수를 흉내 내려고 필드를 직접 바꿔요
        RentalId r06 = new RentalId("A", "R06");
        tx.executeWithoutResult(status -> {
            Rental r = em.find(Rental.class, r06);
            log.line("처음:              stationId=%s, station=%s", r.getStationId(), r.getStation().getNameKo());
            try { stationId.set(r, "S4"); } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
            em.flush();
            log.line("필드만 바꾸고 flush: stationId=%s, station=%s", r.getStationId(), r.getStation().getNameKo());
        });
        tx.executeWithoutResult(status -> {
            Rental r = em.find(Rental.class, r06);
            log.line("새로 읽으면:       stationId=%s, station=%s", r.getStationId(), r.getStation().getNameKo());
            // #region sync
            r.departFrom(em.find(Station.class, new StationId("A", "S2")));       // 둘을 함께 바꿔요
            // #endregion
            log.line("departFrom:        stationId=%s, station=%s", r.getStationId(), r.getStation().getNameKo());
        });
        log.save();
    }

    @Test @DisplayName("복합 외래키는 다른 지역의 대여소를 막는다")
    void foreignKeyGuards() {
        Observation log = Observation.start("13-guard");
        tx.executeWithoutResult(status -> em.persist(new Station(new StationId("B", "S7"), "B 지역에만 있는 곳")));
        // #region guard
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            Station other = em.find(Station.class, new StationId("B", "S7"));
            Rental.open(new RentalId("A", "X1"), other, "u1",
                    Instant.parse("2026-06-01T00:00:00Z"));
        })).satisfies(e -> log.line("엔티티 메서드: %s", e.getMessage()));

        assertThatThrownBy(() -> jdbc.update("""
                insert into rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state)
                values ('A', 'X1', 'S7', 'u1', '2026-06-01 00:00:00', 'OPEN')"""))
                .satisfies(e -> log.line("DB의 외래키:   %s",
                        NestedExceptionUtils.getMostSpecificCause(e).getClass()
                                .getSimpleName()));
        // #endregion
        log.save();
    }
}
