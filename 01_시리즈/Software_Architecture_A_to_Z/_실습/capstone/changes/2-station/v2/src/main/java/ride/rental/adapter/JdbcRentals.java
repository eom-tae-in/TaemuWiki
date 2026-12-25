package ride.rental.adapter;

import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.*;
import ride.rental.*;
import ride.rental.application.RentalStore;
import ride.rental.domain.Rental;

record JdbcRentals(JdbcTemplate db) implements RentalStore, PendingReturns, BikesAtStation {
    private static final RowMapper<Rental> RENTAL = (rs, n) -> new Rental(rs.getString("tenant"), rs.getString("rental"), rs.getString("rider"), rs.getString("bike"),
            rs.getString("request_key"), rs.getString("command"), Rides.State.valueOf(rs.getString("state")), Instant.ofEpochMilli(rs.getLong("started_ms")), at(rs.getObject("returned_ms", Long.class)), rs.getString("returned_station"));
    private static final RowMapper<Waiting> WAITING = (rs, n) -> new Waiting(new RentalReturned(rs.getString("tenant"), rs.getString("event_id"), rs.getString("rental_id"), rs.getString("rider"), rs.getString("bike"), Instant.ofEpochMilli(rs.getLong("at_ms")), rs.getString("station")),
            PendingReturns.State.valueOf(rs.getString("state")), rs.getInt("attempts"), Instant.ofEpochMilli(rs.getLong("queued_ms")), rs.getString("last_error"));
    private static Instant at(Long ms) { return ms == null ? null : Instant.ofEpochMilli(ms); }

    @Override public boolean lockRegion(String t) { return db.queryForObject("SELECT is_open FROM region WHERE tenant=? FOR UPDATE", Boolean.class, t); }
    @Override public void setRegion(String t, boolean open) { db.update("UPDATE region SET is_open=? WHERE tenant=?", open, t); }
    @Override public int nextNumber(String t) { db.update("UPDATE region SET rentals=rentals+1 WHERE tenant=?", t); return db.queryForObject("SELECT rentals FROM region WHERE tenant=?", Integer.class, t); }
    @Override public Optional<Rental> byKey(String t, String rider, String key) { return db.query("SELECT * FROM rental WHERE tenant=? AND rider=? AND request_key=?", RENTAL, t, rider, key).stream().findFirst(); }
    @Override public Optional<Rental> lock(String t, String id) { return db.query("SELECT * FROM rental WHERE tenant=? AND rental=? FOR UPDATE", RENTAL, t, id).stream().findFirst(); }
    @Override public Optional<Rental> lockByCommand(String t, String c) { return db.query("SELECT * FROM rental WHERE tenant=? AND command=? FOR UPDATE", RENTAL, t, c).stream().findFirst(); }
    @Override public List<Rental> startedBefore(Instant limit) { return db.query("SELECT * FROM rental WHERE state='UNLOCKING' AND started_ms<? FOR UPDATE", RENTAL, limit.toEpochMilli()); }
    @Override public boolean reserve(String t, String bike) { return db.update("UPDATE bike SET state='RESERVED' WHERE tenant=? AND bike=? AND state='FREE'", t, bike) == 1; }

    @Override public void add(Rental r) {
        db.update("INSERT INTO rental(tenant,rental,rider,bike,request_key,command,state,started_ms) VALUES(?,?,?,?,?,?,?,?)", r.tenant(), r.id(), r.rider(), r.bike(), r.key(), r.command(), r.state().name(), r.startedAt().toEpochMilli());
    }
    @Override public void save(Rental r) {
        db.update("UPDATE rental SET state=?, returned_ms=?, returned_station=? WHERE tenant=? AND rental=?", r.state().name(), r.returnedAt() == null ? null : r.returnedAt().toEpochMilli(), r.station(), r.tenant(), r.id());
        var bike = switch (r.state()) { case RETURNED, FAILED -> "FREE"; case UNLOCKING -> "RESERVED"; default -> r.state().name(); };
        db.update("UPDATE bike SET state=?, station=COALESCE(?, station) WHERE tenant=? AND bike=?", bike, r.station(), r.tenant(), r.bike());
    }

    // ---- 보낼 일 ----
    @Override public void enqueue(RentalReturned e, Instant now) {
        db.update("INSERT INTO outbox(tenant,event_id,rental_id,rider,bike,at_ms,station,state,attempts,next_ms,queued_ms) VALUES(?,?,?,?,?,?,?,'WAITING',0,0,?)", e.tenant(), e.eventId(), e.rentalId(), e.rider(), e.bike(), e.returnedAt().toEpochMilli(), e.station(), now.toEpochMilli());
    }
    @Override public List<Waiting> due(Instant now, int limit) { return db.query("SELECT * FROM outbox WHERE state='WAITING' AND next_ms<=? ORDER BY queued_ms, event_id LIMIT ?", WAITING, now.toEpochMilli(), limit); }
    @Override public void acknowledge(String t, String e) { db.update("UPDATE outbox SET state='DELIVERED' WHERE tenant=? AND event_id=?", t, e); }
    @Override public void failed(String t, String e, Instant next, String why) { db.update("UPDATE outbox SET attempts=attempts+1, next_ms=?, last_error=? WHERE tenant=? AND event_id=? AND state='WAITING'", next.toEpochMilli(), why, t, e); }
    @Override public void hold(String t, String e, String why) { db.update("UPDATE outbox SET state='HELD', attempts=attempts+1, last_error=? WHERE tenant=? AND event_id=?", why, t, e); }
    @Override public void release(String t, String e) { db.update("UPDATE outbox SET state='WAITING', next_ms=0 WHERE tenant=? AND event_id=? AND state='HELD'", t, e); }
    @Override public List<Waiting> open(String t) { return db.query("SELECT * FROM outbox WHERE tenant=? AND state IN ('WAITING','HELD') ORDER BY queued_ms, event_id", WAITING, t); }

    @Override public List<Free> all() { return db.query("SELECT tenant, station, bike FROM bike WHERE state='FREE' ORDER BY tenant, station, bike", (rs, n) -> new Free(rs.getString(1), rs.getString(2), rs.getString(3))); }
}
