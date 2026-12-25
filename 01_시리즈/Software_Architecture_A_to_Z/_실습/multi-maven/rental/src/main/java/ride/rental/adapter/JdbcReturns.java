package ride.rental.adapter;

import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import ride.rental.PendingReturns;
import ride.rental.RentalReturned;
import ride.rental.application.ReturnStore;
import ride.rental.domain.Rental;

record JdbcReturns(JdbcTemplate db) implements ReturnStore, PendingReturns {
    @Override
    public Rental lock(String tenant, String rentalId) {
        return db.queryForObject("""
                SELECT * FROM rental WHERE tenant=? AND rental_id=? FOR UPDATE
                """, (rs, row) -> {
            Long ms = rs.getObject("at_ms", Long.class);
            return new Rental(tenant, rentalId, rs.getString("rider"), rs.getString("bike"),
                rs.getString("event_id"), ms == null ? null : Instant.ofEpochMilli(ms));
        }, tenant, rentalId);
    }

    @Override
    public void save(Rental r) {
        int n = db.update("""
                UPDATE rental SET event_id=?, at_ms=?
                WHERE tenant=? AND rental_id=? AND event_id IS NULL
                """, r.eventId(), r.returnedAt().toEpochMilli(), r.tenant(), r.id());
        if (n != 1) throw new IllegalStateException("missing or closed rental");
    }

    @Override
    public void enqueue(RentalReturned e) {
        db.update("""
                INSERT INTO outbox(tenant,event_id,rental_id,rider,bike,at_ms)
                VALUES(?,?,?,?,?,?)
                """, e.tenant(), e.eventId(), e.rentalId(), e.rider(), e.bike(),
                e.returnedAt().toEpochMilli());
    }

    @Override
    public Optional<RentalReturned> find(String tenant, String eventId) {
        return db.query("""
                SELECT * FROM outbox WHERE tenant=? AND event_id=? AND delivered=FALSE
                """, (rs, row) -> new RentalReturned(tenant, eventId, rs.getString("rental_id"),
                rs.getString("rider"), rs.getString("bike"),
                Instant.ofEpochMilli(rs.getLong("at_ms"))), tenant, eventId)
                .stream().findFirst();
    }

    @Override
    public void acknowledge(String tenant, String eventId) {
        db.update("UPDATE outbox SET delivered=TRUE WHERE tenant=? AND event_id=?",
                tenant, eventId);
    }
}
