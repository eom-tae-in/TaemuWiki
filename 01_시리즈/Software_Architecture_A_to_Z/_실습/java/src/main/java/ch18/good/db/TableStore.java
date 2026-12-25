package ch18.good.db;

import ch18.good.domain.Rental;
import ch18.good.usecase.CloseRental;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;

public final class TableStore implements CloseRental.Store {
    private final JdbcTemplate db;
    public TableStore(JdbcTemplate db) { this.db = db; }
    @Override public Rental load(String id) { Long ms = db.queryForObject("SELECT at_ms FROM rental WHERE id=?", Long.class, id); return new Rental(id, ms == null ? null : Instant.ofEpochMilli(ms)); }
    @Override public void save(Rental r) { db.update("UPDATE rental SET at_ms=? WHERE id=?", r.closedAt().toEpochMilli(), r.id()); }
}
