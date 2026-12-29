package pebble.measure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 33장 앞부분. 빠른지 재기 전에, 데이터와 결과가 맞는지부터 확인해요. */
class Ch33ListTest {

    /** 생성 규칙만 보고 자바로 계산한 정답이에요. DB에 묻지 않아요. */
    static final List<RentalItem> EXPECTED = IntStream.range(0, BigData.SIZE).mapToObj(BigData::rental)
            .filter(r -> r.tenant().equals("A") && r.station().equals("S1") && r.state().equals("CLOSED"))
            .filter(r -> !r.startedUtc().toInstant(java.time.ZoneOffset.UTC).isBefore(Ways.FROM) && r.startedUtc().toInstant(java.time.ZoneOffset.UTC).isBefore(Ways.UNTIL))
            .sorted(java.util.Comparator.comparing(BigData.RentalRow::startedUtc).thenComparing(BigData.RentalRow::id).reversed())
            .map(r -> new RentalItem(r.id(), r.startedUtc().toInstant(java.time.ZoneOffset.UTC), "가람역", r.fee(),
                    BigData.attempts(Integer.parseInt(r.id().substring(1))).stream().filter(a -> a.state().equals("CAPTURED")).mapToLong(BigData.AttemptRow::amount).sum()))
            .toList();

    @Test @DisplayName("10만 건이 규칙대로 들어갔다")
    void data() {
        Observation log = Observation.start("33-data");
        String target = " from rental r where r.tenant_id='A' and r.station_id='S1' and r.ride_state='CLOSED' and r.started_utc >= '2026-02-01 00:00:00' and r.started_utc < '2026-02-08 00:00:00'";
        String joined = target.replace(" where", " left join payment_attempt p on p.tenant_id=r.tenant_id and p.rental_id=r.rental_id where");
        long rentals = n("select count(*)" + target), attempts = n("select count(p.attempt_id)" + joined), rows = n("select count(*)" + joined);
        long billed = n("select sum(r.fee_krw)" + target), paid = n("select sum(case when p.pay_state='CAPTURED' then p.amount_krw else 0 end)" + joined);
        List<String> first = Lab.jdbc.queryForList("select r.rental_id" + target + " order by r.started_utc desc, r.rental_id desc limit 20", String.class);
        log.line("대여 %,d건, 결제 시도 %,d건", BigData.count(Lab.jdbc, "rental"), BigData.count(Lab.jdbc, "payment_attempt"))
           .line("조건에 맞는 대여 %,d건, 그 결제 시도 %,d건, 왼쪽 조인 %,d행", rentals, attempts, rows)
           .line("청구 %,d원, 성공 %,d원, 미수 %,d원", billed, paid, billed - paid)
           .line("첫 20건: %s … %s", first.getFirst(), first.getLast()).save();
        assertThat(List.of(rentals, attempts, rows, billed, paid)).containsExactly(3_024L, 3_360L, 3_696L, 3_024_000L, 2_688_000L);
        assertThat(first.getFirst()).isEqualTo("R037759");
        assertThat(first.getLast()).isEqualTo("R037738");
        assertThat(EXPECTED).hasSize(3_024);
    }

    private static List<RentalItem> read(Variant v, Ways.Way way, Cursor cursor, int size) { return v.call(em -> way.page(em, cursor, size)); }

    private static long n(String sql) { return Lab.jdbc.queryForObject(sql, Long.class); }

    @Test @DisplayName("네 방법의 결과가 첫 쪽, 큰 쪽, 다음 쪽, 빈 쪽에서 모두 같다")
    void sameAnswer() {
        Observation log = Observation.start("33-same");
        try (Variant v = Lab.plain(Map.of())) {
            Ways.ALL.forEach((name, way) -> {
                assertThat(read(v, way, null, 20)).as(name).isEqualTo(EXPECTED.subList(0, 20));
                assertThat(read(v, way, null, 500)).as(name).isEqualTo(EXPECTED.subList(0, 500));
                Cursor c20 = Cursor.after(EXPECTED.get(19));
                assertThat(read(v, way, c20, 20)).as(name).isEqualTo(EXPECTED.subList(20, 40));
                Cursor end = Cursor.after(EXPECTED.getLast());
                assertThat(read(v, way, end, 20)).as(name).isEmpty();
                log.line("%s: 첫 20건, 첫 500건, 다음 20건, 끝난 뒤가 모두 정답과 같음", name);
            });
            // 끝까지 넘겨 보기. 한 쪽의 크기를 7로 해서 같은 시각의 두 건이 쪽의 경계에 걸리게 해요
            for (int size : new int[] {20, 7}) {
                List<RentalItem> all = new ArrayList<>();
                int pages = 0, ties = 0;
                Cursor cursor = null;
                while (true) {
                    Cursor now = cursor;
                    List<RentalItem> page = read(v, Ways::dto, now, size);
                    if (page.isEmpty()) break;
                    if (cursor != null && page.getFirst().startedUtc().equals(cursor.startedUtc())) ties++;
                    all.addAll(page);
                    pages++;
                    cursor = Cursor.after(page.getLast());
                }
                assertThat(all).isEqualTo(EXPECTED);
                log.line("%d건씩 끝까지: %d쪽, 모두 %,d건, 겹친 번호 %d개, 같은 시각이 경계에 걸린 곳 %d번", size, pages, all.size(), all.size() - new HashSet<>(all).size(), ties);
            }
        }
        log.save();
    }

    @Test @DisplayName("마지막 시각만 넘기면 같은 시각의 다음 건을 잃는다")
    void timeOnlyCursor() {
        Observation log = Observation.start("33-lost");
        try (Variant v = Lab.plain(Map.of())) {
            List<String> all = new ArrayList<>();
            java.time.Instant until = Ways.UNTIL;
            while (true) {
                java.time.Instant before = until;
                List<RentalItem> page = v.call(em -> em.createQuery("""
                        select new pebble.measure.RentalItem(r.id.rentalId, r.startedUtc, 's', r.feeKrw, 0L)
                        from Rental r
                        where r.id.tenantId = 'A' and r.stationId = 'S1' and r.rideState = CLOSED
                          and r.startedUtc >= :from and r.startedUtc < :before
                        order by r.startedUtc desc, r.id.rentalId desc""", RentalItem.class)
                        .setParameter("from", Ways.FROM).setParameter("before", before).setMaxResults(7).getResultList());
                if (page.isEmpty()) break;
                if (all.size() < 14) log.line("%d쪽: %s", all.size() / 7 + 1, page.stream().map(RentalItem::rentalId).toList());
                page.forEach(r -> all.add(r.rentalId()));
                until = page.getLast().startedUtc();
            }
            log.line("시각만 넘겨 끝까지: %,d건. 정답은 %,d건이라 %,d건을 잃었어요", all.size(), EXPECTED.size(), EXPECTED.size() - all.size()).save();
            assertThat(all.size()).isLessThan(EXPECTED.size());
        }
    }

    @Test @DisplayName("SQL의 수, 읽은 행, 만든 엔티티의 수를 센다")
    void counts() {
        Observation log = Observation.start("33-counts");
        log.line("방법 | 한 쪽 | SQL 실행 | 읽은 행 | 만든 엔티티");
        try (Variant v = Lab.traced(Map.of())) {
            Statistics s = v.emf.unwrap(SessionFactory.class).getStatistics();
            for (int size : new int[] {20, 500}) {
                Ways.ALL.forEach((name, way) -> {
                    SqlTrace.clear();
                    s.clear();
                    v.call(em -> way.page(em, null, size));
                    long rows = SqlTrace.events().stream().filter(SqlTrace.Event::isSql).mapToLong(e -> e.rows == null ? 0 : e.rows).sum();
                    log.line("%s | %d | %d | %,d | %,d", name, size, SqlTrace.sqlCount(), rows, s.getEntityLoadCount());
                    if (size == 20) {
                        Observation sql = Observation.start("33-sql-" + name.replaceAll(" .*", "").replace("전용", "DTO"));
                        v.call(em -> way.page(em, null, 20));
                        sql.sql().save();
                    }
                });
            }
        }
        log.save();
    }
}
