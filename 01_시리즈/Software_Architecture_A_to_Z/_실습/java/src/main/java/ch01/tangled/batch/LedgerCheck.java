package ch01.tangled.batch;

import java.time.Instant;

public class LedgerCheck {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    public String check(String tenant, Instant at, int paid) { return paid == (at.isBefore(CUT) ? 200 : 300) ? "정상" : "이상한 지급"; }
}
