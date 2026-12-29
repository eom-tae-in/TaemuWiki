package pebble.exercise;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Tuple;
import jakarta.persistence.TypedQuery;
import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import pebble.station.Station;
import pebble.station.StationId;
import org.hibernate.Hibernate;
import org.hibernate.Session;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.data.repository.Repository;

/** 연습문제 13, 17~21, 23의 답을 직접 실행해 확인해요. */
class ExercisePart4To6Test extends LabTest {

    static final Instant FROM = Instant.parse("2026-05-17T15:00:00Z"), UNTIL = Instant.parse("2026-05-18T15:00:00Z");

    @Test @DisplayName("13: 대여소만 A로 거르면 B 지역의 대여가 끼어든다")
    void filterOnStationOnly() {
        Observation log = Observation.start("ex-13");
        // #region ex13
        String sql = """
                select r.tenant_id, r.rental_id, s.name_ko from rental r
                join station s on s.station_id = r.station_id
                where s.tenant_id = 'A' order by r.tenant_id, r.rental_id""";
        // #endregion
        List<String> rows = SqlTrace.verify(() -> jdbc.query(sql, (rs, n) -> rs.getString(1) + "/" + rs.getString(2) + " " + rs.getString(3)));
        log.line("%d행", rows.size());
        rows.forEach(r -> log.line("  %s", r));
        log.save();
        assertThat(rows).hasSize(8).contains("B/R02 가람역");
    }

    // #region ex17
    interface Rentals extends Repository<Rental, RentalId> {
        List<Rental> findByStationId(String stationId);         // Rental.stationId 필드
        List<Rental> findByStation_Id(StationId id);            // Rental.station 안의 id
    }
    // #endregion

    @Test @DisplayName("17: 밑줄은 어디서 끊을지 알려 준다")
    void underscore() {
        Observation log = Observation.start("ex-17");
        tx.executeWithoutResult(s -> {
            Rentals rentals = new JpaRepositoryFactory(em).getRepository(Rentals.class);
            SqlTrace.clear();
            int byText = rentals.findByStationId("S1").size();
            log.line("findByStationId(\"S1\"): %d건", byText).sql().line("");
            SqlTrace.clear();
            int byKey = rentals.findByStation_Id(new StationId("A", "S1")).size();
            log.line("findByStation_Id(A/S1): %d건", byKey).sql();
            assertThat(byText).isGreaterThan(byKey);
        });
        log.save();
    }

    @Test @DisplayName("18: 조건을 where로 옮기면 S3과 S4가 사라진다")
    void onAndWhere() {
        Observation log = Observation.start("ex-18");
        // #region ex18
        String inOn = """
                select s.id.stationId as station, coalesce(sum(r.feeKrw), 0) as billed
                from Station s
                left join Rental r on r.station = s and r.rideState = CLOSED
                     and r.startedUtc >= :from and r.startedUtc < :until
                where s.id.tenantId = 'A'
                group by s.id.stationId order by s.id.stationId""";
        String inWhere = """
                select s.id.stationId as station, coalesce(sum(r.feeKrw), 0) as billed
                from Station s
                left join Rental r on r.station = s
                     and r.startedUtc >= :from and r.startedUtc < :until
                where s.id.tenantId = 'A' and r.rideState = CLOSED
                group by s.id.stationId order by s.id.stationId""";
        // #endregion
        log.line("on에 두면:    %s", billed(inOn)).line("where에 두면: %s", billed(inWhere)).save();
        assertThat(billed(inOn)).hasSize(4);
        assertThat(billed(inWhere)).containsExactly("S1=2000", "S2=500");
    }

    private List<String> billed(String jpql) {
        return tx.execute(s -> em.createQuery(jpql, Tuple.class).setParameter("from", FROM).setParameter("until", UNTIL)
                .getResultList().stream().map(t -> t.get("station") + "=" + t.get("billed")).toList());
    }

    // #region ex19
    /** 사용자가 적은 %와 _를 글자 그대로 찾게 바꿔요. 이스케이프 문자는 !예요. */
    static String escape(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private List<String> named(String part) {
        return em.createQuery("""
                select s.nameKo from Station s
                where s.id.tenantId = 'A' and s.nameKo like :pattern escape '!'
                order by s.id.stationId""", String.class)
                .setParameter("pattern", "%" + escape(part) + "%").getResultList();
    }
    // #endregion

    @Test @DisplayName("19: 이스케이프하지 않은 %는 모든 이름과 맞는다")
    void nameContains() {
        Observation log = Observation.start("ex-19");
        tx.executeWithoutResult(s -> em.persist(new Station(new StationId("A", "S8"), "50% 할인역")));
        tx.executeWithoutResult(s -> {
            List<String> raw = em.createQuery("select s.nameKo from Station s where s.id.tenantId = 'A' and s.nameKo like :p order by s.id.stationId", String.class)
                    .setParameter("p", "%" + "%" + "%").getResultList();
            log.line("'%%'를 그대로 넣으면:  %s", raw);
            log.line("'%%'를 이스케이프하면: %s", named("%"));
            log.line("'역'으로 찾으면:      %s", named("역"));
            assertThat(raw).hasSize(5);
            assertThat(named("%")).containsExactly("50% 할인역");
        });
        log.save();
    }

    @Test @DisplayName("20: 대역 객체를 문자열에 붙이면 SELECT가 나간다")
    void proxyToString() {
        Observation log = Observation.start("ex-20");
        tx.executeWithoutResult(status -> {
            // #region ex20
            Rental rental = em.find(Rental.class, new RentalId("A", "R02"));
            long before = SqlTrace.count("select");
            String text = "대여소 " + rental.getStation();
            // #endregion
            log.line("추가 SELECT %d번, 읽었나 %s", SqlTrace.count("select") - before, Hibernate.isInitialized(rental.getStation()));
            log.line("찍힌 글자 %s", text.replaceAll("@[0-9a-f]+", "@…"));
            assertThat(SqlTrace.count("select") - before).isEqualTo(1);
        });
        log.save();
    }

    @Test @DisplayName("21: 대여 1,000건, 대여소 40곳, 배치 100이면 12번, 끄면 1,041번")
    void thousand() {
        Observation log = Observation.start("ex-21");
        SqlTrace.verify(() -> {
            List<Object[]> places = new ArrayList<>(), rides = new ArrayList<>();
            for (int i = 1; i <= 40; i++) places.add(new Object[] {"M" + i, "6월 대여소 " + i});
            for (int i = 1; i <= 1_000; i++) rides.add(new Object[] {"J%04d".formatted(i), "M" + (i % 40 + 1)});
            jdbc.batchUpdate("insert into station (tenant_id, station_id, name_ko) values ('A', ?, ?)", places);
            return jdbc.batchUpdate("""
                    insert into rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
                    values ('A', ?, ?, 'U9', '2026-06-10 00:00:00', 'CLOSED', 1000)""", rides);
        });
        for (int size : new int[] {100, 1}) {
            tx.executeWithoutResult(status -> {
                SqlTrace.clear();
                // #region ex21
                em.unwrap(Session.class).setFetchBatchSize(size);      // 1이면 하나씩 읽어요
                List<Rental> june = em.createQuery("select r from Rental r "
                        + "where r.id.tenantId = 'A' and r.riderId = 'U9'", Rental.class)
                        .getResultList();
                june.forEach(r -> r.getStation().getNameKo());
                june.forEach(r -> r.getAttempts().size());
                // #endregion
                log.line("배치 크기 %d: 대여 %,d건, SELECT %,d번", size, june.size(), SqlTrace.count("select"));
                assertThat(SqlTrace.count("select")).isEqualTo(size == 100 ? 12 : 1_041);
            });
        }
        log.save();
    }

    @Test @DisplayName("23: 방향이 섞인 정렬은 or로 풀어 쓴다")
    void mixedCursor() {
        Observation log = Observation.start("ex-23");
        // #region ex23
        String next = """
                select r from Rental r
                where r.id.tenantId = 'A' and r.rideState = CLOSED
                  and (r.startedUtc < :time
                       or (r.startedUtc = :time and r.id.rentalId > :id))
                order by r.startedUtc desc, r.id.rentalId asc""";
        // #endregion
        tx.executeWithoutResult(status -> {
            Instant time = Instant.parse("2027-01-01T00:00:00Z");
            String id = "";
            List<String> all = new ArrayList<>();
            while (true) {
                TypedQuery<Rental> query = em.createQuery(next, Rental.class).setParameter("time", time).setParameter("id", id).setMaxResults(2);
                List<Rental> page = query.getResultList();
                if (page.isEmpty()) break;
                List<String> ids = page.stream().map(r -> r.getId().getRentalId()).toList();
                log.line("%s", ids);
                all.addAll(ids);
                time = page.getLast().getStartedUtc();
                id = page.getLast().getId().getRentalId();
            }
            assertThat(all).containsExactly("R07", "R05", "R03", "R04", "R02", "R01");
        });
        // 커서가 R03일 때 한 번에 비교하면
        List<String> tuple = SqlTrace.verify(() -> jdbc.queryForList("""
                select rental_id from rental
                where tenant_id = 'A' and ride_state = 'CLOSED'
                  and (started_utc, rental_id) < (timestamp '2026-05-18 00:00:00', 'R03')
                order by started_utc desc, rental_id""", String.class));
        log.line("커서 R03에서 (시각, 번호) < (…)로 쓰면: %s", tuple).save();
        assertThat(tuple).doesNotContain("R04");
    }
}
