package ch01.gathered.batch;

import ch01.gathered.reward.ReturnPoints;
import java.time.Instant;

public class LedgerCheck {
    private final ReturnPoints points = new ReturnPoints();

    public String check(String tenant, Instant at, int paid) { return paid == points.of(tenant, at) ? "정상" : "이상한 지급"; }
}
