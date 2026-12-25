package ride.rewards.adapter;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import ride.rental.RentalReturned;
import ride.rewards.application.RewardBook;
import ride.rewards.MyRewards.Unpaid;
import ride.rewards.domain.ReturnPolicy.Pay;

record JdbcRewardBook(JdbcTemplate db) implements RewardBook {
    private static final RowMapper<Fact> FACT = (rs, row) ->
            new Fact(rs.getString("rental_id"), rs.getString("rider"),
                     rs.getString("bike"), rs.getLong("at_ms"),
                     rs.getString("station"));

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
                INSERT INTO inbox(tenant,event_id,rental_id,rider,bike,at_ms,station)
                VALUES(?,?,?,?,?,?,?)
                """, e.tenant(), e.eventId(), e.rentalId(), e.rider(), e.bike(),
                e.returnedAt().toEpochMilli(), e.station());
    }

    @Override
    public void grant(RentalReturned e, Pay pay) {
        db.update("""
                INSERT INTO reward_ledger
                (tenant,rental_id,purpose,rider,bike,at_ms,policy_version,points,station)
                VALUES(?,?,'RETURN',?,?,?,?,?,?)
                """, e.tenant(), e.rentalId(), e.rider(), e.bike(),
                e.returnedAt().toEpochMilli(), pay.version(), pay.points(), e.station());
        db.update("DELETE FROM reward_unpaid WHERE tenant=? AND rental_id=?", e.tenant(), e.rentalId());
    }

    @Override
    public void note(RentalReturned e, Unpaid why, String policy) {
        db.update("DELETE FROM reward_unpaid WHERE tenant=? AND rental_id=?", e.tenant(), e.rentalId());
        db.update("INSERT INTO reward_unpaid(tenant,rental_id,why,policy_version) VALUES(?,?,?,?)", e.tenant(), e.rentalId(), why.name(), policy);
    }
}
