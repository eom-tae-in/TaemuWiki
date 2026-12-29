package pebble.part9;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import pebble.LabTest;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.stats.DtoStationStats;
import pebble.stats.Period;
import pebble.stats.Report;
import pebble.stats.StationDay;
import pebble.stats.StationStats;
import pebble.stats.StatsQueries;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** 32장. 서로 다른 두 방법이 같은 답을 내는지, 답이 맞는지 독립 SQL로 다시 확인해요. */
class Ch32StatsTest extends LabTest {

    static final Period MAY_18 = Period.of(LocalDate.of(2026, 5, 18), 1);

    @Autowired Map<String, StationStats> ways;               // dto와 sql
    @Autowired StatsQueries queries;

    static String show(StationDay d) {
        return "%s: 대여 %d, 이용자 %d, 청구 %,d, 성공 %,d, 미수 %,d".formatted(d.stationId() == null ? d.name() : d.stationId() + " " + d.name(), d.rentals(), d.riders(), d.billedKrw(), d.paidKrw(), d.unpaidKrw());
    }

    // #region independent
    /** 검산용 SQL이에요. 조인을 쓰지 않고 칸마다 따로 세서, 두 구현과 다른 길로 가요. */
    static final String CHECK = """
            select s.station_id,
              (select count(*)
                from rental r where %1$s) as rentals,
              (select count(distinct r.rider_id)
                from rental r where %1$s) as riders,
              (select coalesce(sum(r.fee_krw), 0)
                from rental r where %1$s) as billed,
              (select coalesce(sum(p.amount_krw), 0) from payment_attempt p
                where p.tenant_id = 'A' and p.pay_state = 'CAPTURED'
                  and exists (select 1 from rental r
                              where r.rental_id = p.rental_id and %1$s)) as paid
            from station s where s.tenant_id = 'A' order by s.station_id
            """.formatted("""
            r.tenant_id = 'A' and r.station_id = s.station_id
                    and r.ride_state = 'CLOSED'
                    and r.started_utc >= '2026-05-17 15:00:00'
                    and r.started_utc < '2026-05-18 15:00:00'""");
    // #endregion

    @Test @DisplayName("두 방법과 독립 SQL이 같은 답을 낸다")
    void sameAnswer() {
        Observation log = Observation.start("32-answer");
        Report dto = ways.get("dto").report("A", MAY_18);
        Report sql = ways.get("sql").report("A", MAY_18);
        dto.stations().forEach(d -> log.line("%s", show(d)));
        log.line("%s", show(dto.total())).save();
        assertThat(sql).isEqualTo(dto);
        List<List<Long>> check = SqlTrace.verify(() -> jdbc.query(CHECK, (rs, n) -> List.of(rs.getLong("rentals"), rs.getLong("riders"), rs.getLong("billed"), rs.getLong("paid"))));
        assertThat(dto.stations().stream().map(d -> List.of(d.rentals(), d.riders(), d.billedKrw(), d.paidKrw())).toList()).isEqualTo(check);
        assertThat(check).containsExactly(List.of(2L, 2L, 2000L, 2000L), List.of(2L, 2L, 500L, 200L), List.of(0L, 0L, 0L, 0L), List.of(0L, 0L, 0L, 0L));
        assertThat(dto.total()).isEqualTo(new StationDay(null, "합계", 4, 3, 2500, 2200));
    }

    @Test @DisplayName("두 방법이 DB에서 받아 오는 줄 수와 SQL 수")
    void cost() {
        Observation log = Observation.start("32-cost");
        for (String way : List.of("dto", "sql")) {
            SqlTrace.clear();
            ways.get(way).report("A", MAY_18);
            List<Integer> rows = SqlTrace.events().stream().filter(e -> "select".equals(e.kind) || "with".equals(e.kind)).map(e -> e.rows).toList();
            log.line("%s: SQL %d번, 받은 줄 %s = %d", way, rows.size(), rows, rows.stream().mapToInt(Integer::intValue).sum());
        }
        log.save();
        for (String way : List.of("dto", "sql")) {
            Observation sql = Observation.start("32-" + way + "-sql");
            ways.get(way).report("A", MAY_18);
            sql.sql().save();
        }
    }

    @Test @DisplayName("데이터를 바꿔도 두 방법이 같은 답을 낸다")
    void counterExamples() {
        Observation log = Observation.start("32-counter");
        Map<String, Runnable> cases = new LinkedHashMap<>();
        cases.put("실패만 한 결제", () -> jdbc.update("insert into payment_attempt values ('A','P90','R05','FAILED',500)"));
        cases.put("한 대여를 네 번에 나눠 냄", () -> {
            jdbc.update("delete from payment_attempt where tenant_id='A' and rental_id='R03'");
            for (int i = 0; i < 4; i++) jdbc.update("insert into payment_attempt values ('A',?,'R03','CAPTURED',250)", "P8" + i);
        });
        cases.put("B 지역에 같은 번호의 결제를 더함", () -> jdbc.update("insert into payment_attempt values ('B','P04','R02','CAPTURED',9000)"));
        cases.put("요금이 모두 같음", () -> jdbc.update("update rental set fee_krw = 1000 where tenant_id='A' and ride_state='CLOSED'"));
        cases.forEach((name, change) -> {
            pebble.lab.LabData.reset(jdbc);
            change.run();
            Report dto = ways.get("dto").report("A", MAY_18);
            assertThat(ways.get("sql").report("A", MAY_18)).as(name).isEqualTo(dto);
            log.line("%s → %s", name, show(dto.total()));
        });
        pebble.lab.LabData.reset(jdbc);
        Period quiet = Period.of(LocalDate.of(2026, 5, 25), 1);
        Report none = ways.get("dto").report("A", quiet);
        assertThat(ways.get("sql").report("A", quiet)).isEqualTo(none);
        assertThat(none.stations()).hasSize(4);
        log.line("아무도 안 탄 날 → 대여소 %d줄, %s", none.stations().size(), show(none.total()));
        Report b = ways.get("dto").report("B", MAY_18);
        assertThat(ways.get("sql").report("B", MAY_18)).isEqualTo(b);
        log.line("B 지역 → %s", show(b.total())).save();
    }

    @Test @DisplayName("조회 사이에 커밋이 끼어들면 있었던 적 없는 숫자가 나온다")
    void betweenQueries() {
        Observation log = Observation.start("32-between");
        log.line("바뀌기 전: %s", show(ways.get("dto").report("A", MAY_18).total()));
        for (int level : new int[] {TransactionDefinition.ISOLATION_READ_COMMITTED, TransactionDefinition.ISOLATION_REPEATABLE_READ}) {
            pebble.lab.LabData.reset(jdbc);
            TransactionTemplate reading = new TransactionTemplate(tx.getTransactionManager());
            reading.setIsolationLevel(level);
            Report mixed = reading.execute(s -> {
                var stations = queries.stations("A");
                var rentals = queries.closedRentals("A", MAY_18);
                payElsewhere();                                                       // 다른 요청이 여기서 커밋해요
                return DtoStationStats.combine(stations, rentals, queries.paidByRental("A", MAY_18));
            });
            log.line("%s: %s", level == TransactionDefinition.ISOLATION_READ_COMMITTED ? "READ COMMITTED " : "REPEATABLE READ", show(mixed.total()));
            if (level == TransactionDefinition.ISOLATION_REPEATABLE_READ) assertThat(mixed.total().paidKrw()).isEqualTo(2200);
        }
        log.line("바뀐 뒤:   %s", show(ways.get("dto").report("A", MAY_18).total())).save();
        assertThat(log.text()).contains("READ COMMITTED : 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,500");
    }

    /** 다른 연결에서 한 트랜잭션으로: R06을 1,000원에 반납하고 결제까지, R04의 남은 300원도 결제해요. */
    private void payElsewhere() {
        Thread other = new Thread(() -> tx.executeWithoutResult(s -> {
            jdbc.update("update rental set ride_state='CLOSED', fee_krw=1000 where tenant_id='A' and rental_id='R06'");
            jdbc.update("insert into payment_attempt values ('A','P06','R06','CAPTURED',1000)");
            jdbc.update("insert into payment_attempt values ('A','P07','R04','CAPTURED',300)");
        }));
        other.start();
        try { other.join(); } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }

    @Test @DisplayName("그럴듯하게 틀린 SQL 여덟 가지의 합계")
    void wrongAnswers() {
        Observation log = Observation.start("32-wrong");
        String day = "r.tenant_id = 'A' and r.ride_state = 'CLOSED' and r.started_utc >= '2026-05-17 15:00:00' and r.started_utc < '2026-05-18 15:00:00'";
        String join = " left join payment_attempt p on p.tenant_id = r.tenant_id and p.rental_id = r.rental_id and p.pay_state = 'CAPTURED'";
        String cols = "select count(distinct r.rental_id) c, count(distinct r.rider_id) u, sum(r.fee_krw) b, coalesce(sum(p.amount_krw),0) p from rental r";
        String pre = " left join (select %s rental_id, sum(amount_krw) amount_krw from payment_attempt where %s group by %s rental_id) p on p.rental_id = r.rental_id %s";
        String ok = pre.formatted("tenant_id,", "pay_state='CAPTURED'", "tenant_id,", "and p.tenant_id = r.tenant_id");
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put("맞는 답", cols + ok + " where " + day);
        wrong.put("붙인 다음 바로 더함", cols.replace("count(distinct r.rental_id)", "count(*)") + join + " where " + day);
        wrong.put("요금에 distinct", cols.replace("sum(r.fee_krw)", "sum(distinct r.fee_krw)") + join + " where " + day);
        wrong.put("결제에 지역을 안 씀", cols + pre.formatted("", "pay_state='CAPTURED'", "", "") + " where " + day);
        wrong.put("실패한 결제도 더함", cols + pre.formatted("tenant_id,", "1=1", "tenant_id,", "and p.tenant_id = r.tenant_id") + " where " + day);
        wrong.put("결제 없는 대여를 버림", cols + ok.replace("left join", "join") + " where " + day);
        wrong.put("UTC 날짜로 자름", cols + ok + " where r.tenant_id = 'A' and r.ride_state = 'CLOSED' and cast(r.started_utc as date) = date '2026-05-18'");
        wrong.forEach((name, sql) -> {
            Map<String, Object> m = SqlTrace.verify(() -> jdbc.queryForMap(sql));
            long b = ((Number) m.get("b")).longValue(), p = ((Number) m.get("p")).longValue();
            log.line("%s | %s | %s | %,d | %,d | %,d", name, m.get("c"), m.get("u"), b, p, b - p);
        });
        Report right = ways.get("dto").report("A", MAY_18);
        log.line("대여소별 이용자를 더함 | %d | %d | %,d | %,d | %,d", right.total().rentals(), right.stations().stream().mapToLong(StationDay::riders).sum(), right.total().billedKrw(), right.total().paidKrw(), right.total().unpaidKrw());
        Integer stations = SqlTrace.verify(() -> jdbc.queryForObject("select count(distinct s.station_id) from station s join rental r on r.tenant_id = s.tenant_id and r.station_id = s.station_id where " + day, Integer.class));
        log.line("대여소를 join으로 붙임: 합계는 맞고 대여소가 %d줄 (맞는 답은 4줄)", stations).save();
        assertThat(log.text()).contains("맞는 답 | 4 | 3 | 2,500 | 2,200 | 300").contains("더함 | 5 | 3 | 3,500").contains("distinct | 4 | 3 | 1,500");
    }

    @Test @DisplayName("Hibernate의 HQL로도 먼저 더할 수 있다")
    void hql() {
        // #region hql
        String hql = """
                with target as (
                  select r.id.rentalId as rentalId, r.stationId as stationId,
                         r.riderId as riderId, r.feeKrw as fee
                  from Rental r
                  where r.id.tenantId = :tenant and r.rideState = CLOSED
                    and r.startedUtc >= :from and r.startedUtc < :until
                ), paid as (
                  select p.rentalId as rentalId, sum(p.amountKrw) as amount
                  from PaymentAttempt p
                  where p.id.tenantId = :tenant and p.payState = CAPTURED
                    and p.rentalId in (select t.rentalId from target t)
                  group by p.rentalId
                )
                select s.id.stationId, s.nameKo, count(t.rentalId),
                       count(distinct t.riderId),
                       coalesce(sum(t.fee), 0), coalesce(sum(p.amount), 0)
                from Station s
                left join target t on t.stationId = s.id.stationId
                left join paid p on p.rentalId = t.rentalId
                where s.id.tenantId = :tenant
                group by s.id.stationId, s.nameKo
                order by s.id.stationId""";
        // #endregion
        Observation log = Observation.start("32-hql");
        List<Object[]> rows = tx.execute(s -> em.createQuery(hql, Object[].class).setParameter("tenant", "A").setParameter("from", MAY_18.from()).setParameter("until", MAY_18.until()).getResultList());
        List<StationDay> days = rows.stream().map(r -> new StationDay((String) r[0], (String) r[1], (Long) r[2], (Long) r[3], ((Number) r[4]).longValue(), ((Number) r[5]).longValue())).toList();
        days.forEach(d -> log.line("%s", show(d)));
        log.line("SQL %d번", SqlTrace.sqlCount()).save();
        assertThat(days).isEqualTo(ways.get("sql").report("A", MAY_18).stations());
    }

    @Test @DisplayName("JoinCheck가 실제 조인 행을 검산하고, 잘못된 입력은 거절한다")
    void joinCheck() throws Exception {
        Observation log = Observation.start("32-joincheck");
        java.nio.file.Path out = java.nio.file.Files.createTempDirectory("joincheck");
        assertThat(javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", out.toString(), LabFiles.joinCheck().toString())).isZero();
        try (var loader = new java.net.URLClassLoader(new java.net.URL[] {out.toUri().toURL()})) {
            var totals = loader.loadClass("JoinCheck").getDeclaredMethod("totals", List.class);
            var row = loader.loadClass("JoinCheck$Row").getDeclaredConstructors()[0];
            totals.setAccessible(true);
            row.setAccessible(true);
            // #region five-rows
            String fiveRows = """
                    select r.tenant_id, r.rental_id, r.rider_id, r.fee_krw,
                           p.attempt_id, p.amount_krw
                    from rental r
                    left join payment_attempt p
                      on p.tenant_id = r.tenant_id and p.rental_id = r.rental_id
                     and p.pay_state = 'CAPTURED'
                    where r.tenant_id = 'A' and r.ride_state = 'CLOSED'
                      and r.started_utc >= '2026-05-17 15:00:00'
                      and r.started_utc <  '2026-05-18 15:00:00'
                    order by r.rental_id, p.attempt_id""";
            // #endregion
            List<Object[]> five = SqlTrace.verify(() -> jdbc.query(fiveRows, (rs, n) -> new Object[] {rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getString(5), rs.getObject(6, Integer.class)}));
            log.line("DB의 다섯 행: %s", check(totals, row, five));
            log.line("같은 결제가 두 번: %s", check(totals, row, plus(five, "A", "R02", "U1", 1000, "P02", 600)));
            log.line("같은 대여에 다른 요금: %s", check(totals, row, plus(five, "A", "R03", "U2", 1200, null, null)));
            log.line("다른 지역의 행: %s", check(totals, row, plus(five, "B", "R02", "U1", 8000, "P02", 8000))).save();
            assertThat(log.text()).contains("[5, 4, 3, 2500, 2200, 300]").contains("duplicate payment").contains("conflicting bill").contains("unexpected tenant");
        }
    }

    private static List<Object[]> plus(List<Object[]> rows, Object... extra) {
        var all = new java.util.ArrayList<>(rows);
        all.add(extra);
        return all;
    }

    private static String check(java.lang.reflect.Method totals, java.lang.reflect.Constructor<?> row, List<Object[]> rows) throws Exception {
        var made = new java.util.ArrayList<>();
        for (Object[] r : rows) made.add(row.newInstance(r));
        try { return java.util.Arrays.toString((long[]) totals.invoke(null, made)); }
        catch (java.lang.reflect.InvocationTargetException e) { return "거절 - " + e.getCause().getMessage(); }
    }
}
