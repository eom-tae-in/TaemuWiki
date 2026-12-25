package ch01.tangled.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public class ReturnHandler {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    /** 반납을 저장하고 포인트까지 정해요. */
    public void close(String tenant, String rental, Instant at, Map<String, Instant> rentals, List<Integer> ledger) {
        rentals.put(tenant + ":" + rental, at);
        ledger.add(at.isBefore(CUT) ? 200 : 300);
    }
}
