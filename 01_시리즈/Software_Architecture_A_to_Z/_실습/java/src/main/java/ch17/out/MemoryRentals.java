package ch17.out;

import ch17.app.Rentals;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** 시험할 때 쓰는 저장소. */
public final class MemoryRentals implements Rentals {
    private final Map<String, Rental> table = new ConcurrentHashMap<>();
    public void seed(String tenant, String id) { table.put(tenant + "/" + id, new Rental(tenant, id, null)); }

    @Override public Optional<Rental> find(String tenant, String id) { return Optional.ofNullable(table.get(tenant + "/" + id)); }
    @Override public boolean closeIfOpen(String tenant, String id, Instant at) {
        var done = new boolean[1];
        table.computeIfPresent(tenant + "/" + id, (k, r) -> { if (r.closedAt() != null) return r; done[0] = true; return new Rental(tenant, id, at); });
        return done[0];
    }
}
