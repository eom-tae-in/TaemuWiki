package pebble.stats;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import pebble.rental.RentalId;
import pebble.stats.StatsQueries.ClosedRental;
import pebble.stats.StatsQueries.Paid;
import pebble.stats.StatsQueries.StationName;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 방법 1: 조회 셋을 자바에서 합쳐요. */
@Component("dto")
public class DtoStationStats implements StationStats {

    private final StatsQueries queries;

    public DtoStationStats(StatsQueries queries) { this.queries = queries; }

    // #region report
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Report report(String tenantId, Period period) {
        return combine(queries.stations(tenantId),
                queries.closedRentals(tenantId, period),
                queries.paidByRental(tenantId, period));
    }

    public static Report combine(List<StationName> stations,
                                 List<ClosedRental> rentals, List<Paid> paid) {
        Map<RentalId, Long> paidOf = paid.stream()
                .collect(Collectors.toMap(Paid::rentalId, Paid::amountKrw));
        Map<String, List<ClosedRental>> byStation = rentals.stream()
                .collect(Collectors.groupingBy(ClosedRental::stationId));
        List<StationDay> rows = stations.stream()     // 대여소가 기준이라 0건도 남아요
                .map(s -> sum(s.stationId(), s.name(),
                        byStation.getOrDefault(s.stationId(), List.of()), paidOf))
                .toList();
        // 합계의 이용자는 대여소별 수를 더하지 않고 처음부터 다시 세요
        return new Report(rows, sum(null, "합계", rentals, paidOf));
    }

    // #region sum
    private static StationDay sum(String id, String name,
                                  Collection<ClosedRental> rentals,
                                  Map<RentalId, Long> paidOf) {
        Set<String> riders = new HashSet<>();
        long billed = 0;
        long paid = 0;
        for (ClosedRental r : rentals) {
            riders.add(r.riderId());
            billed += r.feeKrw();
            paid += paidOf.getOrDefault(r.id(), 0L);   // 낸 적이 없으면 0원
        }
        return new StationDay(id, name, rentals.size(), riders.size(),
                billed, paid);
    }
    // #endregion
    // #endregion
}
