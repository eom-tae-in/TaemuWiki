package pebble.part5;

import static pebble.rental.search.RentalSpecs.inState;
import static pebble.rental.search.RentalSpecs.inTenant;
import static pebble.rental.search.RentalSpecs.riddenBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.rental.Rental;
import pebble.rental.RentalRepository;
import pebble.rental.RideState;
import pebble.rental.search.RentalFilter;
import pebble.rental.search.RentalRow;
import pebble.rental.search.RentalSearch;
import pebble.rental.search.RentalSort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 19장. 선택 검색 조건이 다섯 개로 늘어나면? */
@AutoConfigureMockMvc
class Ch19SearchTest extends LabTest {

    @Autowired RentalSearch search;
    @Autowired RentalRepository rentals;
    @Autowired MockMvcTester mvc;

    @Test @DisplayName("Criteria: 넘긴 조건만 SQL에 들어간다")
    void criteria() {
        Observation log = Observation.start("19-criteria");
        List<RentalRow> all = search.search("A", RentalFilter.none(), RentalSort.NEWEST, 20);
        log.line("조건 없음: %s", ids(all)).sql();
        SqlTrace.clear();
        var day = new RentalFilter.Period(Instant.parse("2026-05-17T15:00:00Z"), Instant.parse("2026-05-18T15:00:00Z"));
        List<RentalRow> five = search.search("A", new RentalFilter("S2", "U1", RideState.CLOSED, day, true), RentalSort.HIGHEST_FEE, 20);
        log.line("").line("다섯 조건 모두: %s", ids(five)).sql();
        log.save();
        assertThat(ids(all)).containsExactly("R07", "R05", "R06", "R04", "R03", "R02", "R01");
        assertThat(ids(five)).containsExactly("R04");
    }

    @Test @DisplayName("Specification: 조각을 이어 붙이고, 지역을 빠뜨리면 섞인다")
    void specifications() {
        Observation log = Observation.start("19-spec");
        // #region spec-use
        Specification<Rental> finishedByU1 = riddenBy("U1")
                .and(inState(RideState.CLOSED));
        List<Rental> forgotten = rentals.findAll(finishedByU1);   // 지역을 빠뜨렸어요
        List<Rental> safe = rentals.findAll(inTenant("A").and(finishedByU1),
                Sort.by("id.rentalId"));
        List<RentalFeeView> projected = rentals.findBy(inTenant("A").and(finishedByU1),
                q -> q.as(RentalFeeView.class).sortBy(Sort.by("id.rentalId")).limit(2)
                .all());
        // #endregion
        log.line("지역을 빠뜨리면: %s", forgotten.stream().map(r -> r.getId().toString()).sorted().toList());
        log.line("지역을 붙이면:   %s", safe.stream().map(r -> r.getId().toString()).toList());
        log.line("일부 필드만:     %s", projected.stream().map(v -> v.getRiderId() + "=" + v.getFeeKrw()).toList());
        assertThatThrownBy(() -> rentals.findOne(inTenant("A").and(riddenBy("U1"))))
                .satisfies(e -> log.line("findOne에 4건:   %s", e.getClass().getSimpleName()));
        log.save();
        assertThat(forgotten).hasSize(5);
        assertThat(safe).hasSize(4);
    }

    public interface RentalFeeView { String getRiderId(); Integer getFeeKrw(); }

    @Test @DisplayName("검색 API: 지역이 섞이지 않고 허용하지 않은 정렬은 거절한다")
    void api() {
        Observation log = Observation.start("19-api");
        for (String uri : List.of(
                "/tenants/A/rentals?rider=U1&state=CLOSED",
                "/tenants/B/rentals?rider=U1",
                "/tenants/A/rentals?day=2026-05-18&unpaid=true&sort=HIGHEST_FEE",
                "/tenants/A/rentals?sort=feeKrw;drop table rental",
                "/tenants/A/rentals?rider=' or '1'='1")) {
            var response = mvc.get().uri(uri).exchange().getResponse();
            String body;
            try { body = response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8); } catch (java.io.UnsupportedEncodingException e) { throw new IllegalStateException(e); }
            var ids = java.util.regex.Pattern.compile("\"rentalId\":\"(\\w+)\"").matcher(body).results().map(m -> m.group(1)).toList();
            log.line("GET %s", uri).line("  %d %s", response.getStatus(), ids);
        }
        log.save();
        assertThat(mvc.get().uri("/tenants/B/rentals?rider=U1")).hasStatusOk().bodyJson().extractingPath("$[*].stationName").asArray().containsExactly("강변");
        assertThat(mvc.get().uri("/tenants/A/rentals?sort=anything")).hasStatus(400);
    }

    private static List<String> ids(List<RentalRow> rows) { return rows.stream().map(RentalRow::rentalId).toList(); }
}
