package pebble.measure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Table;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.Variant;
import pebble.payment.PaymentAttempt;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import pebble.station.Station;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 35장. 반납한 대여 9만 건을 보관 표로 옮겨요. 규칙 없이 그대로 옮기는 일이에요. */
class Ch35MoveTest {

    @Entity(name = "ArchivedRental") @Table(name = "rental_archive")
    static class ArchivedRental {
        @EmbeddedId RentalId id;
        @Column(name = "station_id", length = 8) String stationId;
        @Column(name = "rider_id", length = 24) String riderId;
        @Column(name = "started_utc") java.time.Instant startedUtc;
        @Column(name = "fee_krw") Integer feeKrw;
        ArchivedRental() {}
        ArchivedRental(Rental r) {
            id = new RentalId(r.getId().getTenantId(), r.getId().getRentalId());
            stationId = r.getStationId(); riderId = r.getRiderId(); startedUtc = r.getStartedUtc(); feeKrw = r.getFeeKrw();
        }
    }

    @BeforeAll static void table() {
        drop();
        Lab.jdbc.execute("create table rental_archive (tenant_id varchar(8) not null, rental_id varchar(24) not null, station_id varchar(8) not null, rider_id varchar(24) not null, started_utc "
                + (LabDb.isMySql() ? "datetime(0)" : "timestamp(0)") + " not null, fee_krw integer, primary key (tenant_id, rental_id))");
    }
    @AfterAll static void drop() { Lab.jdbc.execute("drop table if exists rental_archive"); }

    @Test @DisplayName("같은 9만 건을 세 방법으로 옮긴다")
    void move() {
        Observation log = Observation.start("35-move");
        Map<String, Object> config = Map.of("jakarta.persistence.nonJtaDataSource", Lab.pool, "hibernate.hbm2ddl.auto", "none",
                "hibernate.jdbc.batch_size", 100, "hibernate.generate_statistics", "false");
        try (Variant v = Variant.of(config, Station.class, Rental.class, PaymentAttempt.class, ArchivedRental.class)) {
            Map<String, Runnable> ways = new LinkedHashMap<>();
            ways.put("엔티티로 읽고 저장", () -> { empty(); try (EntityManager em = v.emf.createEntityManager()) { chunks().forEach(c -> byEntity(em, c)); } });
            ways.put("값만 읽고 JDBC로 묶어 저장", () -> { empty(); chunks().forEach(Ch35MoveTest::byJdbc); });
            ways.put("INSERT … SELECT", () -> { empty(); chunks().forEach(Ch35MoveTest::bySql); });
            ways.forEach((name, way) -> { way.run(); assertThat(checked()).as(name).isEqualTo("90,000건, 90,000,000원"); });      // 결과가 같은지 먼저
            log.line("옮긴 것: %s", checked());
            log.line("방법 | 중앙값 ms | 할당 KB");
            Clock.compare(ways, 1, 5).forEach((name, r) -> log.line("%s | %,.0f | %,.0f", name, r.medianMs(), r.medianKb()));
        }
        log.save();
    }

    private static void empty() { Lab.jdbc.execute("truncate table rental_archive"); }

    /** 건수와 합계를 원본과 따로 세요. */
    private static String checked() {
        return Lab.jdbc.queryForObject("select count(*), sum(fee_krw) from rental_archive", (rs, i) -> String.format("%,d건, %,d원", rs.getLong(1), rs.getLong(2)));
    }

    // #region chunk
    /** 번호의 구간 하나예요. 구간마다 커밋해서 오래 붙잡지 않아요. */
    record Chunk(String tenant, String after, String until) {}

    static List<Chunk> chunks() {
        return Stream.of("A", "B").flatMap(tenant -> IntStream.range(0, 100)
                .mapToObj(k -> new Chunk(tenant,
                        k == 0 ? "" : "R%06d".formatted(k * 1_000 - 1),
                        "R%06d".formatted(k * 1_000 + 999)))).toList();
    }
    // #endregion

    // #region by-entity
    static void byEntity(EntityManager em, Chunk c) {
        em.getTransaction().begin();
        em.createQuery("""
                select r from Rental r
                where r.id.tenantId = :tenant and r.rideState = CLOSED
                  and r.id.rentalId > :after and r.id.rentalId <= :until""", Rental.class)
                .setParameter("tenant", c.tenant())
                .setParameter("after", c.after()).setParameter("until", c.until())
                .getResultList().forEach(r -> em.persist(new ArchivedRental(r)));
        em.getTransaction().commit();
        em.clear();                              // 다음 구간 전에 비워요
    }
    // #endregion

    // #region by-jdbc
    static void byJdbc(Chunk c) {
        Lab.tx.executeWithoutResult(s -> {
            List<Object[]> rows = Lab.jdbc.query("""
                    select tenant_id, rental_id, station_id, rider_id,
                           started_utc, fee_krw
                    from rental
                    where tenant_id = ? and ride_state = 'CLOSED'
                      and rental_id > ? and rental_id <= ?""", (rs, i) -> new Object[] {
                    rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                    rs.getObject(5, LocalDateTime.class), rs.getInt(6)},
                    c.tenant(), c.after(), c.until());
            Lab.jdbc.batchUpdate("insert into rental_archive values (?,?,?,?,?,?)", rows);
        });
    }
    // #endregion

    // #region by-sql
    static void bySql(Chunk c) {
        Lab.jdbc.update("""
                insert into rental_archive
                select tenant_id, rental_id, station_id, rider_id,
                       started_utc, fee_krw
                from rental
                where tenant_id = ? and ride_state = 'CLOSED'
                  and rental_id > ? and rental_id <= ?""",
                c.tenant(), c.after(), c.until());
    }
    // #endregion

    @Test @DisplayName("구간을 나누는 방법에 따라 DB가 읽는 길이 달라진다")
    void plans() {
        Observation log = Observation.start("35-chunk");
        String where = " from rental where tenant_id = 'A' and ride_state = 'CLOSED' and rental_id > 'R050000'";
        plan(log, "정렬해서 1,000건씩 끊기", "select *" + where + " order by rental_id limit 1000");
        plan(log, "번호의 구간으로 나누기", "select *" + where + " and rental_id <= 'R051000'");
        log.save();
    }

    private static void plan(Observation log, String name, String sql) {
        log.line("[" + name + "]");
        if (LabDb.isMySql()) log.line(Lab.jdbc.queryForObject("explain format=tree " + sql, String.class).replaceAll("  \\(cost=[\\d.]+ rows=", " (예상 줄 ").stripTrailing());
        else Lab.jdbc.queryForList("explain " + sql, String.class).forEach(l -> log.line(l.replaceAll("  \\(cost=\\S+ rows=(\\d+) width=\\d+\\)", " (예상 줄 $1)")));
    }
}
