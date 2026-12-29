package pebble.rental.search;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import pebble.rental.RideState;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RentalSearchController {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final int MAX_LIMIT = 50;

    private final RentalSearch search;

    RentalSearchController(RentalSearch search) { this.search = search; }

    // #region controller
    @GetMapping("/tenants/{tenantId}/rentals")
    List<RentalRow> search(@PathVariable String tenantId,
                           @RequestParam(required = false) String station,
                           @RequestParam(required = false) String rider,
                           @RequestParam(required = false) RideState state,
                           @RequestParam(required = false) LocalDate day,   // 한국 날짜
                           @RequestParam(defaultValue = "false") boolean unpaid,
                           // 목록에 없으면 400
                           @RequestParam(defaultValue = "NEWEST") RentalSort sort,
                           @RequestParam(defaultValue = "20") int limit) {
        var period = day == null ? null : new RentalFilter.Period(
                day.atStartOfDay(KST).toInstant(),
                day.plusDays(1).atStartOfDay(KST).toInstant());
        return search.search(tenantId,
                new RentalFilter(station, rider, state, period, unpaid), sort,
                Math.clamp(limit, 1, MAX_LIMIT));
    }
    // #endregion
}
