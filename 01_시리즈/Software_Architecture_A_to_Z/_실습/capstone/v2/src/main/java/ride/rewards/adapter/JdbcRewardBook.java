package ride.rewards.adapter;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import ride.rental.RentalReturned;
import ride.rewards.application.RewardBook;
import ride.rewards.domain.ReturnPolicy.Quote;

record JdbcRewardBook(JdbcTemplate db) implements RewardBook {
    private static final RowMapper<Fact> FACT = (rs, row) ->
            new Fact(rs.getString("rental_id"), rs.getString("rider"),
                     rs.getString("bike"), rs.getLong("at_ms"));

    @Override
    public Optional<Fact> seen(String tenant, String eventId) {
        return db.query("SELECT * FROM inbox WHERE tenant=? AND event_id=?",
                        FACT, tenant, eventId).stream().findFirst();
    }

    @Override
    public Optional<Fact> paid(String tenant, String rentalId) {
        return db.query("""
                SELECT * FROM reward_ledger
                WHERE tenant=? AND rental_id=? AND purpose='RETURN'
                """, FACT, tenant, rentalId).stream().findFirst();
    }

    @Override
    public void remember(RentalReturned e) {
        db.update("""
                INSERT INTO inbox(tenant,event_id,rental_id,rider,bike,at_ms)
                VALUES(?,?,?,?,?,?)
                """, e.tenant(), e.eventId(), e.rentalId(), e.rider(), e.bike(),
                e.returnedAt().toEpochMilli());
    }

    @Override
    public void grant(RentalReturned e, Quote quote) {
        db.update("""
                INSERT INTO reward_ledger
                (tenant,rental_id,purpose,rider,bike,at_ms,policy_version,points)
                VALUES(?,?,'RETURN',?,?,?,?,?)
                """, e.tenant(), e.rentalId(), e.rider(), e.bike(),
                e.returnedAt().toEpochMilli(), quote.version(), quote.points());
    }
}
