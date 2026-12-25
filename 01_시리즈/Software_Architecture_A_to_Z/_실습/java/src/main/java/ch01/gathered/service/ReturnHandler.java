package ch01.gathered.service;

import ch01.gathered.reward.ReturnPoints;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public class ReturnHandler {
    private final ReturnPoints points = new ReturnPoints();

    public void close(String tenant, String rental, Instant at, Map<String, Instant> rentals, List<Integer> ledger) {
        rentals.put(tenant + ":" + rental, at);
        ledger.add(points.of(tenant, at));
    }
}
