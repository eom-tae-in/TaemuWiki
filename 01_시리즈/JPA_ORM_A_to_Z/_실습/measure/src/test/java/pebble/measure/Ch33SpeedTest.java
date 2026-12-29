package pebble.measure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import pebble.lab.Observation;
import pebble.lab.Variant;
import pebble.stats.DtoStationStats;
import pebble.stats.Period;
import pebble.stats.Report;
import pebble.stats.SqlStationStats;
import pebble.stats.StatsQueries;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 33장. 인덱스는 고정하고 조회 방식만 바꿔요. SQL 관측 도구와 통계는 껐어요. */
class Ch33SpeedTest {

    @BeforeAll static void indexes() { Lab.ensurePayIndex(); Lab.createListIndex(); }

    @Test @DisplayName("측정한 환경")
    void environment() {
        Observation log = Observation.start("33-env");
        log.line("컴퓨터: CPU %d개, JVM 힙 최대 %,dMB, Java %s", Runtime.getRuntime().availableProcessors(), Runtime.getRuntime().maxMemory() >> 20, System.getProperty("java.version"));
        log.line("DB: %s %s, 같은 컴퓨터의 컨테이너", pebble.lab.LabDb.isMySql() ? "MySQL" : "PostgreSQL", Lab.jdbc.queryForObject("select version()", String.class).replaceAll("^PostgreSQL (\\S+).*", "$1"));
        log.line("DB의 데이터 캐시: %s", pebble.lab.LabDb.isMySql() ? Lab.jdbc.queryForObject("select concat(@@innodb_buffer_pool_size div 1048576, 'MB (innodb_buffer_pool_size)')", String.class) : Lab.jdbc.queryForObject("select current_setting('shared_buffers')", String.class) + " (shared_buffers)");
        log.line("커넥션 풀 %d개, 동시에 부르는 요청 1개", Lab.POOL).save();
    }

    @Test @DisplayName("네 방법의 시간과 할당한 메모리")
    void speed() {
        Observation log = Observation.start("33-speed");
        log.line("방법 | 한 쪽 | 중앙값 ms | p95 ms | 할당 KB");
        try (Variant v = Lab.plain(Map.of())) {
            for (int size : new int[] {20, 500}) {
                Map<String, Runnable> ways = new LinkedHashMap<>();
                List<RentalItem> expected = Ch33ListTest.EXPECTED.subList(0, size);
                Ways.ALL.forEach((name, way) -> ways.put(name, () -> assertThat((List<RentalItem>) v.call(em -> way.page(em, null, size))).hasSize(expected.size())));
                Ways.ALL.forEach((name, way) -> assertThat((List<RentalItem>) v.call(em -> way.page(em, null, size))).as(name).isEqualTo(expected));   // 결과가 같은지 먼저
                Clock.compare(ways, size == 20 ? 200 : 20, size == 20 ? 300 : 60).forEach((name, r) ->
                        log.line("%s | %d | %.1f | %.1f | %,.0f", name, size, r.medianMs(), r.p95Ms(), r.medianKb()));
            }
        }
        log.save();
    }

    @Test @DisplayName("뒤쪽 페이지: 건너뛰기와 이어 읽기")
    void deepPage() {
        Observation log = Observation.start("33-deep");
        int skip = 3_000;
        RentalItem last = Ch33ListTest.EXPECTED.get(skip - 1);
        try (Variant v = Lab.plain(Map.of())) {
            Map<String, Runnable> ways = new LinkedHashMap<>();
            ways.put("첫 쪽", () -> v.call(em -> Ways.dto(em, null, 20)));
            ways.put("3,000건 뒤 offset", () -> assertThat((List<RentalItem>) v.call(em -> Ways.dtoOffset(em, skip, 20))).isEqualTo(Ch33ListTest.EXPECTED.subList(skip, skip + 20)));
            ways.put("3,000건 뒤 이어 읽기", () -> assertThat((List<RentalItem>) v.call(em -> Ways.dto(em, Cursor.after(last), 20))).isEqualTo(Ch33ListTest.EXPECTED.subList(skip, skip + 20)));
            Clock.compare(ways, 100, 200).forEach((name, r) -> log.line("%s | %.1f | %.1f", name, r.medianMs(), r.p95Ms()));
        }
        log.save();
    }

    @Test @DisplayName("32장의 두 통계를 10만 건에서")
    void stats() {
        Observation log = Observation.start("33-stats");
        log.line("기간 | 방법 | 받은 줄 | 중앙값 ms | 할당 KB");
        try (Variant v = Lab.plain(Map.of())) {
            for (int days : new int[] {1, 7, 100}) {
                Period period = new Period(java.time.Instant.parse(days == 100 ? "2026-01-01T00:00:00Z" : "2026-02-01T00:00:00Z"), java.time.Instant.parse(days == 100 ? "2026-01-01T00:00:00Z" : "2026-02-01T00:00:00Z").plus(java.time.Duration.ofDays(days)));
                SqlStationStats sql = new SqlStationStats(Lab.pool);
                Report a = v.call(em -> new DtoStationStats(new StatsQueries(em)).report("A", period));
                assertThat(sql.report("A", period)).isEqualTo(a);
                long paid = Lab.jdbc.queryForObject("select count(distinct p.rental_id) from payment_attempt p join rental r on r.tenant_id=p.tenant_id and r.rental_id=p.rental_id where r.tenant_id='A' and r.ride_state='CLOSED' and p.pay_state='CAPTURED' and r.started_utc >= ? and r.started_utc < ?", Long.class, java.time.LocalDateTime.ofInstant(period.from(), java.time.ZoneOffset.UTC), java.time.LocalDateTime.ofInstant(period.until(), java.time.ZoneOffset.UTC));
                Map<String, Runnable> ways = new LinkedHashMap<>();
                ways.put("DTO 조합", () -> v.call(em -> new DtoStationStats(new StatsQueries(em)).report("A", period)));
                ways.put("SQL 집계", () -> sql.report("A", period));
                Map<String, Long> rows = Map.of("DTO 조합", 2 + a.total().rentals() + paid, "SQL 집계", 3L);
                Clock.compare(ways, 10, days == 100 ? 20 : 60).forEach((name, r) -> log.line("%d일 | %s | %,d | %.1f | %,.0f", days, name, rows.get(name), r.medianMs(), r.medianKb()));
            }
        }
        log.save();
    }
}
