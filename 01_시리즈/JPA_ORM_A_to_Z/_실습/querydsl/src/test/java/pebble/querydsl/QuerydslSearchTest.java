package pebble.querydsl;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import jakarta.persistence.EntityManager;
import pebble.PebbleApplication;
import pebble.lab.LabData;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SpyConfig;
import pebble.lab.SqlTrace;
import pebble.rental.RideState;
import pebble.rental.search.RentalFilter;
import pebble.rental.search.RentalRow;
import pebble.rental.search.RentalSearch;
import pebble.rental.search.RentalSort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/** 19장. Querydsl로 만든 검색이 Criteria 구현과 같은 답을 내는지 확인해요. */
@SpringBootTest(classes = PebbleApplication.class)
@Import(SpyConfig.class)
class QuerydslSearchTest {

    @Autowired EntityManager em;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired RentalSearch criteria;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) { LabDb.register(registry, "pebble_querydsl"); }

    @BeforeEach
    void reset() { LabData.reset(jdbc); }

    @Test @DisplayName("두 구현의 결과가 모든 조합에서 같다")
    void sameAsCriteria() {
        Observation log = Observation.start("19-querydsl");
        RentalSearch querydsl = new QuerydslRentalSearch(em);
        var day = new RentalFilter.Period(Instant.parse("2026-05-17T15:00:00Z"), Instant.parse("2026-05-18T15:00:00Z"));
        int combinations = 0;
        for (String tenant : List.of("A", "B"))
            for (String station : new String[] {null, "S1", "S2"})
                for (String rider : new String[] {null, "U1"})
                    for (RideState state : new RideState[] {null, RideState.CLOSED, RideState.OPEN})
                        for (var period : new RentalFilter.Period[] {null, day})
                            for (boolean unpaid : new boolean[] {false, true})
                                for (RentalSort sort : RentalSort.values()) {
                                    var filter = new RentalFilter(station, rider, state, period, unpaid);
                                    List<RentalRow> a = criteria.search(tenant, filter, sort, 20);
                                    List<RentalRow> b = tx.execute(s -> querydsl.search(tenant, filter, sort, 20));
                                    assertThat(b).as("%s %s %s", tenant, filter, sort).isEqualTo(a);
                                    combinations++;
                                }
        log.line("조건 조합 %d가지에서 Criteria와 Querydsl의 결과가 같아요", combinations);
        SqlTrace.clear();
        tx.executeWithoutResult(s -> querydsl.search("A", new RentalFilter("S2", "U1", RideState.CLOSED, day, true), RentalSort.HIGHEST_FEE, 20));
        log.line("다섯 조건을 모두 넣은 SQL").sql();
        log.save();
    }
}
