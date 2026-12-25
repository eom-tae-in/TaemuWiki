package ch01.gathered.report;

import ch01.gathered.reward.ReturnPoints;
import java.time.Instant;
import java.util.List;

public class MonthlyReport {
    private final ReturnPoints points = new ReturnPoints();

    public int expected(String tenant, List<Instant> returns) { return returns.stream().mapToInt(at -> points.of(tenant, at)).sum(); }
}
