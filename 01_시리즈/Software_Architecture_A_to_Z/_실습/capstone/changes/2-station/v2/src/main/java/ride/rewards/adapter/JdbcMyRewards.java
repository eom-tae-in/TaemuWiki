package ride.rewards.adapter;

import java.util.*;
import org.springframework.jdbc.core.*;
import ride.rewards.MyRewards;

/** 원장을 바로 읽어요. 사본이 없으니 늘 완전해요. */
record JdbcMyRewards(JdbcTemplate db) implements MyRewards {
    private static final RowMapper<Item> ITEM = (rs, n) -> new Item(rs.getString("rental_id"), rs.getString("purpose"), rs.getString("policy_version"), rs.getInt("points"));

    @Override public Statement of(String tenant, String rider) {
        var items = db.query("SELECT * FROM reward_ledger WHERE tenant=? AND rider=? ORDER BY at_ms, rental_id", ITEM, tenant, rider);
        return new Statement(true, items.stream().mapToInt(Item::points).sum(), items);
    }
    private static final RowMapper<Decision> DECISION = (rs, n) -> new Decision(rs.getString("rental_id"), Unpaid.valueOf(rs.getString("why")), rs.getString("policy_version"));
    @Override public Optional<Decision> unpaidFor(String tenant, String rental) { return db.query("SELECT * FROM reward_unpaid WHERE tenant=? AND rental_id=?", DECISION, tenant, rental).stream().findFirst(); }
    @Override public List<Decision> needStation(String tenant) { return db.query("SELECT * FROM reward_unpaid WHERE tenant=? AND why='NEEDS_STATION' ORDER BY rental_id", DECISION, tenant); }
    @Override public Optional<Item> paidFor(String tenant, String rental) {
        return db.query("SELECT * FROM reward_ledger WHERE tenant=? AND rental_id=? AND purpose='RETURN'", ITEM, tenant, rental).stream().findFirst();
    }
}
