package pebble.measure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 33장. 조회 방식은 ④로 고정하고 인덱스만 바꿔요. */
class Ch33IndexTest {

    @Test @DisplayName("같은 SQL이 인덱스에 따라 읽는 행의 수가 달라진다")
    void indexes() {
        Observation log = Observation.start("33-index");
        Lab.drop("rental", Lab.LIST_INDEX);
        if (!LabDb.isMySql()) Lab.drop("payment_attempt", Lab.PAY_INDEX);
        log.line("[처음] 표를 만들 때 생긴 인덱스");
        for (String t : List.of("rental", "payment_attempt")) Lab.indexes(t).forEach(i -> log.line("  %s: %s", t, i));
        String sql = sqlOf(em -> Ways.dto(em, null, 20));
        measure(log, "처음", sql, "33-plan-1");
        if (!LabDb.isMySql()) {
            Lab.ensurePayIndex();
            measure(log, "결제 인덱스를 더함", sql, "33-plan-2");
        }
        Lab.createListIndex();
        measure(log, "목록 인덱스를 더함", sql, "33-plan-3");
        log.line("[끝] 남은 인덱스");
        for (String t : List.of("rental", "payment_attempt")) Lab.indexes(t).forEach(i -> log.line("  %s: %s", t, i));
        log.save();
        assertThat(Lab.indexes("rental").toString()).contains(Lab.LIST_INDEX);
    }

    @Test @DisplayName("뒤쪽 페이지에서 offset은 앞의 행을 모두 읽고 버린다")
    void deepPageRows() {
        Lab.ensurePayIndex();
        Lab.createListIndex();
        Observation log = Observation.start("33-deep-plan");
        RentalItem last = Ch33ListTest.EXPECTED.get(2_999);
        log.line("[3,000건 건너뛰기: offset]");
        rentalScan(sqlOf(em -> Ways.dtoOffset(em, 3_000, 20))).forEach(l -> log.line("%s", l));
        log.line("[3,000건 뒤부터: 마지막 줄의 시각과 번호로 이어 읽기]");
        rentalScan(sqlOf(em -> Ways.dto(em, Cursor.after(last), 20))).forEach(l -> log.line("%s", l));
        log.save();
    }

    /** 대여를 읽는 줄만 남겨요. 결제의 합은 돌려줄 20건에만 구해서 두 방법이 같아요. */
    private static List<String> rentalScan(String sql) {
        return explain(sql).stream().filter(l -> l.contains("rental r1_0") || l.contains("on r1_0") || l.contains("Limit") || l.contains("Filter: ((r1_0")).map(String::strip).toList();
    }

    @Test @DisplayName("연습문제 33: 시각이 앞에 오는 인덱스로 첫 20건을 찾으면 몇 줄을 읽나")
    void timeFirstIndex() {
        Observation log = Observation.start("ex-33");
        // #region ex33
        String page = """
                select rental_id from rental
                where tenant_id = 'A' and station_id = '%s' and ride_state = 'CLOSED'
                  and started_utc >= timestamp '2026-02-01 00:00:00'
                  and started_utc <  timestamp '2026-02-08 00:00:00'
                order by started_utc desc, rental_id desc limit 20""";
        // #endregion
        Lab.createListIndex();
        log.line("(tenant_id, station_id, ride_state, started_utc, rental_id)");
        for (String station : List.of("S1", "S9")) log.line("  %s: %s", station, scanned(page.formatted(station)));
        Lab.drop("rental", Lab.LIST_INDEX);
        Lab.jdbc.execute("create index ix_time_first on rental (tenant_id, started_utc, rental_id)");
        Lab.analyze();
        try {
            log.line("(tenant_id, started_utc, rental_id)");
            for (String station : List.of("S1", "S9")) {
                String hinted = LabDb.isMySql() ? page.replace("select ", "select /*+ INDEX(rental ix_time_first) */ ") : page;   // 다른 인덱스를 고르지 않게 해요
                log.line("  %s: %s", station, scanned(hinted.formatted(station)));
            }
        } finally {
            Lab.jdbc.execute(LabDb.isMySql() ? "drop index ix_time_first on rental" : "drop index ix_time_first");
            Lab.createListIndex();
        }
        log.save();
    }

    private static String scanned(String sql) {
        return explain(sql).stream().map(String::strip).filter(l -> l.contains("rows=") || l.contains("Removed")).map(l -> l.replaceAll("^(-> +)?(Limit|Filter|.*[Ss]can|Rows Removed|Index lookup).*?((?:rows=\\d+)|(?:Filter: \\d+)).*$", "$2 $3")).collect(java.util.stream.Collectors.joining(" / "));
    }

    private static void measure(Observation log, String when, String sql, String plan) {
        Observation p = Observation.start(plan);
        explain(sql).forEach(l -> p.line("%s", l));
        p.save();
        try (Variant v = Lab.plain(Map.of())) {
            var r = Clock.compare(Map.of("x", () -> assertThat((List<RentalItem>) v.call(em -> Ways.dto(em, null, 20))).isEqualTo(Ch33ListTest.EXPECTED.subList(0, 20))), 20, 60).get("x");
            log.line("[%s] 첫 20건: 중앙값 %.1fms, p95 %.1fms", when, r.medianMs(), r.p95Ms());
        }
    }

    /** Hibernate가 만든 SQL을 그대로 가져와 ?에 값을 채워요. */
    private static String sqlOf(java.util.function.Function<jakarta.persistence.EntityManager, ?> query) {
        try (Variant v = Lab.traced(Map.of())) {
            SqlTrace.clear();
            v.call(query);
            SqlTrace.Event e = SqlTrace.events().stream().filter(SqlTrace.Event::isSql).findFirst().orElseThrow();
            String sql = e.sql;
            for (String bind : e.binds) sql = sql.replaceFirst("\\?", bind.matches("\\d+") ? bind : bind.startsWith("R") ? "'" + bind + "'" : "timestamp '" + bind.replace("T", " ").replace("Z", "") + "'");
            return sql;
        }
    }

    /** 실제로 실행한 계획에서 비용과 시간을 빼고, 읽은 행과 반복 횟수만 남겨요. */
    static List<String> explain(String sql) {
        List<String> lines = Lab.jdbc.queryForList((LabDb.isMySql() ? "explain analyze " : "explain (analyze, costs off, timing off, summary off, buffers off) ") + sql, String.class);
        return lines.stream().flatMap(String::lines)
                .map(l -> l.replaceAll("\\s*\\(cost=[^)]*\\)", "").replaceAll("actual time=[\\d.e+-]+ ", "").replaceAll("\\(actual rows=", "(rows=").replaceAll("[a-z]+1_0[.]", "")).toList();
    }
}
