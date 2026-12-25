package ch01.tangled.report;

import java.time.Instant;
import java.util.List;

public class MonthlyReport {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    public int expected(String tenant, List<Instant> returns) {
        int sum = 0;
        for (var at : returns) sum += at.isBefore(CUT) ? 200 : 300;
        return sum;
    }
}
