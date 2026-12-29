package pebble.part3;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import pebble.LabTest;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 10장. A 지역 S1과 B 지역 S1을 어떻게 구분할까? */
class Ch10CompositeKeyTest extends LabTest {

    // #region broken-key
    /** 지역을 빠뜨리고 대여소 번호만 비교하는 잘못된 키예요. */
    static final class BrokenId {
        final String tenantId;
        final String stationId;
        BrokenId(String tenantId, String stationId) {
            this.tenantId = tenantId;
            this.stationId = stationId;
        }
        @Override public boolean equals(Object o) {
            return o instanceof BrokenId b && stationId.equals(b.stationId);
        }
        @Override public int hashCode() { return Objects.hash(stationId); }
    }
    // #endregion

    @Test @DisplayName("지역을 빠뜨린 equals는 다른 지역의 대여소를 덮는다")
    void brokenEquals() {
        Observation log = Observation.start("10-broken");
        // #region broken-map
        List<Station> all = tx.execute(s ->
                em.createQuery("select s from Station s "
                        + "order by s.id.tenantId, s.id.stationId", Station.class)
                        .getResultList());

        Map<BrokenId, String> broken = new HashMap<>();
        Map<StationId, String> correct = new HashMap<>();
        for (Station s : all) {
            broken.put(new BrokenId(s.getId().getTenantId(), s.getId().getStationId()),
                    s.getNameKo());
            correct.put(s.getId(), s.getNameKo());
        }
        // #endregion
        log.line("DB의 대여소 %d곳", all.size());
        log.line("잘못된 키로 만든 Map: %d곳, A/S1을 찾으면 %s", broken.size(), broken.get(new BrokenId("A", "S1")));
        log.line("올바른 키로 만든 Map: %d곳, A/S1을 찾으면 %s", correct.size(), correct.get(new StationId("A", "S1")));
        log.save();
        assertThat(broken).hasSize(4);
        assertThat(correct).hasSize(5);
    }

    @Test @DisplayName("같은 컨텍스트에서 A/S1과 B/S1을 함께 다뤄도 섞이지 않는다")
    void bothTenants() {
        Observation log = Observation.start("10-both");
        tx.executeWithoutResult(status -> {
            Station a = em.find(Station.class, new StationId("A", "S1"));
            Station b = em.find(Station.class, new StationId("B", "S1"));
            log.line("A/S1 = %s, B/S1 = %s, 같은 객체인가 %s", a.getNameKo(), b.getNameKo(), a == b);
            a.rename("가람역 2번 출구");
        });
        log.line("이름을 바꾼 뒤 A/S1 = %s, B/S1 = %s", committedName("A", "S1"), committedName("B", "S1")).save();
        assertThat(committedName("B", "S1")).isEqualTo("강변");
    }

    @Test @DisplayName("Java는 대소문자를 구분하는데 DB는 구분하지 않을 수 있다")
    void caseSensitivity() {
        Observation log = Observation.start("10-case");
        // #region case
        StationId upper = new StationId("A", "S1");
        StationId lower = new StationId("a", "s1");
        log.line("Java에서 같은가: %s", upper.equals(lower));
        Integer rows = SqlTrace.verify(() -> jdbc.queryForObject(
                "select count(*) from station where tenant_id = 'a' "
                        + "and station_id = 's1'", Integer.class));
        log.line("DB에서 'a/s1'로 찾은 행: %d개", rows);
        // #endregion
        tx.executeWithoutResult(status -> {
            Station first = em.find(Station.class, upper);
            Station second = em.find(Station.class, lower);
            log.line("find(a/s1)의 결과: %s", second == null ? "null" : second.getId() + ", A/S1과 같은 객체인가 " + (first == second));
        });
        log.save();
    }

    @Test @DisplayName("키 열의 순서가 뒤집힌 조건도 기본키 인덱스를 쓴다")
    void explain() {
        Observation log = Observation.start("10-explain");
        String sql = "select * from station s where (s.station_id, s.tenant_id) in (('S1', 'A'))";
        if (LabDb.isMySql()) {
            Map<String, Object> plan = jdbc.queryForMap("explain " + sql);
            log.line("type=%s, key=%s, rows=%s", plan.get("type"), plan.get("key"), plan.get("rows"));
        } else {
            jdbc.execute("set enable_seqscan = off");        // 표가 5행뿐이라 인덱스를 쓸 수 있는지만 확인해요
            jdbc.queryForList("explain " + sql, String.class).forEach(l -> log.line("%s", l));
            jdbc.execute("reset enable_seqscan");
        }
        log.save();
    }
}
