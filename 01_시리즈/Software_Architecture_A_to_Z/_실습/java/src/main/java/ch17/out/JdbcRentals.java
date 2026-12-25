package ch17.out;

import ch17.app.Rentals;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** 표에 저장하는 저장소. 조건을 저장문에 넣어 동시에 와도 하나만 돼요. */
public final class JdbcRentals implements Rentals {
    private final JdbcClient db;
    public JdbcRentals(JdbcClient db) { this.db = db; }

    @Override public Optional<Rental> find(String tenant, String id) {
        return db.sql("SELECT at_ms FROM rental WHERE tenant=? AND id=?").params(tenant, id)
                .query((rs, n) -> { long ms = rs.getLong(1); return new Rental(tenant, id, rs.wasNull() ? null : Instant.ofEpochMilli(ms)); }).optional();
    }
    //#region jdbc
    @Override
    public boolean closeIfOpen(String tenant, String id, Instant at) {
        return db.sql("""
                UPDATE rental SET at_ms = ?
                 WHERE tenant = ? AND id = ? AND at_ms IS NULL""")
                .params(at.toEpochMilli(), tenant, id)
                .update() == 1;
    }
    //#endregion
}
