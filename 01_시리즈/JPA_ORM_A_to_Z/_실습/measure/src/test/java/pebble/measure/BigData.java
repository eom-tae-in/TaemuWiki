package pebble.measure;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;

/** 실습 E의 생성기예요. 난수를 쓰지 않아서 누가 실행해도 같은 10만 건이 나와요. */
final class BigData {

    static final int SIZE = 100_000;

    private BigData() {}

    // #region rule
    record RentalRow(String tenant, String id, String station, String rider,
                     LocalDateTime startedUtc, String state, Integer fee) {}
    record AttemptRow(String tenant, String id, String rental, String state,
            int amount) {}

    static RentalRow rental(int i) {
        int d = i / 1000;                                         // 며칠째인지 (0~99)
        int u = i % 1000;                                         // 그날의 몇 번째인지
        boolean open = i % 10 == 0;
        return new RentalRow(u < 800 ? "A" : "B", "R%06d".formatted(i),
                u % 100 < 60 ? "S1" : "S2", "U" + i % 997,
                LocalDateTime.of(2026, 1, 1, 0, 0).plusDays(d).plusSeconds(u / 2 * 120L),
                open ? "OPEN" : "CLOSED", open ? null : 1000);
    }

    static List<AttemptRow> attempts(int i) {
        String tenant = i % 1000 < 800 ? "A" : "B";
        return switch (i % 10) {
            case 0, 2 -> List.of();                               // 결제한 적 없음
            case 1 -> List.of(attempt(tenant, i, 1, "FAILED", 1000),
                              attempt(tenant, i, 2, "CAPTURED", 600),
                              attempt(tenant, i, 3, "CAPTURED", 400));
            default -> List.of(attempt(tenant, i, 1, "CAPTURED", 1000));
        };
    }
    // #endregion

    private static AttemptRow attempt(String tenant, int i, int seq, String state, int amount) {
        return new AttemptRow(tenant, "P%06d-%d".formatted(i, seq), "R%06d".formatted(i), state, amount);
    }

    /** 이미 다 들어 있으면 다시 만들지 않아요. */
    static void ensure(JdbcTemplate jdbc) {
        long rentals = count(jdbc, "rental");
        long attempts = count(jdbc, "payment_attempt");
        if (rentals == SIZE && attempts == SIZE) return;
        for (String table : List.of("payment_attempt", "rental", "station")) jdbc.update("delete from " + table);
        jdbc.batchUpdate("insert into station (tenant_id, station_id, name_ko) values (?, ?, ?)", List.of(
                new Object[] {"A", "S1", "가람역"}, new Object[] {"A", "S2", "도서관"},
                new Object[] {"B", "S1", "강변"}, new Object[] {"B", "S2", "나루터"}));
        for (int from = 0; from < SIZE; from += 5_000) {
            List<Object[]> r = new ArrayList<>();
            List<Object[]> p = new ArrayList<>();
            for (int i = from; i < from + 5_000; i++) {
                RentalRow x = rental(i);
                r.add(new Object[] {x.tenant, x.id, x.station, x.rider, x.startedUtc, x.state, x.fee});
                for (AttemptRow a : attempts(i)) p.add(new Object[] {a.tenant, a.id, a.rental, a.state, a.amount});
            }
            jdbc.batchUpdate("insert into rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw) values (?, ?, ?, ?, ?, ?, ?)", r);
            jdbc.batchUpdate("insert into payment_attempt (tenant_id, attempt_id, rental_id, pay_state, amount_krw) values (?, ?, ?, ?, ?)", p);
        }
    }

    static long count(JdbcTemplate jdbc, String table) { return jdbc.queryForObject("select count(*) from " + table, Long.class); }
}
