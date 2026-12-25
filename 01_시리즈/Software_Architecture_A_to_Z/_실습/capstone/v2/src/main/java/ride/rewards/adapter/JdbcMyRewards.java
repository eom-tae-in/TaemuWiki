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
    @Override public Optional<Item> paidFor(String tenant, String rental) {
        return db.query("SELECT * FROM reward_ledger WHERE tenant=? AND rental_id=? AND purpose='RETURN'", ITEM, tenant, rental).stream().findFirst();
    }
}
