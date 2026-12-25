package ch18.bad.db;

import ch18.bad.domain.Rental;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;

public final class TableStoreDirect {
    private final JdbcTemplate db;
    public TableStoreDirect(JdbcTemplate db) { this.db = db; }
    public Rental load(String id) { Long ms = db.queryForObject("SELECT at_ms FROM rental WHERE id=?", Long.class, id); return new Rental(id, ms == null ? null : Instant.ofEpochMilli(ms)); }
    public void save(String id, Instant at) { db.update("UPDATE rental SET at_ms=? WHERE id=?", at.toEpochMilli(), id); }
}
