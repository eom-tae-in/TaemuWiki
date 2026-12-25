package ride.wallet;

import java.time.InstantSource;
import java.util.*;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import ride.login.*;
import ride.rewards.MyRewards;

/** 지역을 넘는 지갑. 지급은 지역이 하고, 여기는 묶기와 쓰기만 해요. */
@Component
public class JointWallet {
    public record Region(String region, String rider, boolean complete, int earned, int used) { int left() { return earned - used; } }
    public record Statement(String status, Integer balance, List<Region> regions) { }
    public record Part(String source, int points) { }
    public record Settle(String from, String to, long points) { }
    public static class No extends RuntimeException { final String code; No(String code, String words) { super(words); this.code = code; } }

    private final JdbcTemplate db; private final TransactionTemplate tx; private final MyRewards rewards; private final InstantSource clock;
    JointWallet(@Qualifier("walletDb") DataSource ds, MyRewards rewards, InstantSource clock) { db = new JdbcTemplate(ds); tx = new TransactionTemplate(new DataSourceTransactionManager(ds)); this.rewards = rewards; this.clock = clock; }
    private <T> T locked(String account, Supplier<T> work) {
        return tx.execute(s -> { db.update("INSERT INTO account VALUES(?) ON CONFLICT DO NOTHING", account); db.queryForList("SELECT id FROM account WHERE id=? FOR UPDATE", account); return work.get(); });
    }

    //#region link
    /** 이름이나 번호가 같다고 묶지 않아요. 두 로그인이 증거예요. */
    void link(Account me, Who region) {
        locked(me.id(), () -> {
            db.update("""
                INSERT INTO account_link VALUES(?,?,?,'두 로그인',?)
                ON CONFLICT DO NOTHING""", region.tenant(), region.name(),
                me.id(), clock.instant().toEpochMilli());
            var owner = db.queryForObject("""
                SELECT account FROM account_link
                WHERE tenant=? AND rider=?""", String.class,
                region.tenant(), region.name());
            if (!owner.equals(me.id())) throw new No("LINKED_ELSEWHERE",
                    "이미 다른 계정에 묶여 있어요");
            return null;
        });
    }
    //#endregion
    Statement statement(Account me) {
        var regions = db.query("SELECT tenant, rider FROM account_link WHERE account=? ORDER BY linked_ms, tenant", (rs, n) -> region(me, rs.getString(1), rs.getString(2)), me.id());
        boolean whole = regions.stream().allMatch(Region::complete);       // 한 지역이라도 모르면 합계를 말하지 않아요
        return new Statement(whole ? "OK" : "CHECKING", whole ? regions.stream().mapToInt(Region::left).sum() : null, regions);
    }
    private Region region(Account me, String tenant, String rider) {
        var s = rewards.of(tenant, rider);
        int used = db.queryForObject("SELECT COALESCE(SUM(points),0) FROM point_use WHERE account=? AND source=?", Integer.class, me.id(), tenant);
        return new Region(tenant, rider, s.complete(), s.complete() ? s.balance() : 0, used);
    }
    //#region use
    /** 먼저 묶은 지역의 포인트부터 써요(가정). 어느 지역 것인지 남겨요. */
    List<Part> use(Account me, String key, String at, int points) {
        return locked(me.id(), () -> {
            var before = parts(me, key);
            if (!before.isEmpty()) return before;             // 같은 요청이 또 왔어요
            var now = statement(me);
            if (now.balance() == null || now.balance() < points)
                throw new No("NOT_ENOUGH", "지금 쓸 수 있는 포인트가 모자라요");
            int left = points;
            for (var r : now.regions()) {
                int part = Math.min(left, r.left());
                if (part > 0) save(me, key, at, r.region(), part);
                left -= part;
            }
            return parts(me, key);
        });
    }
    //#endregion
    private void save(Account me, String key, String at, String source, int points) { db.update("INSERT INTO point_use VALUES(?,?,?,?,?)", me.id(), key, at, source, points); }
    private List<Part> parts(Account me, String key) { return db.query("SELECT source, points FROM point_use WHERE account=? AND use_key=? ORDER BY source", (rs, n) -> new Part(rs.getString(1), rs.getInt(2)), me.id(), key); }

    /** 준 지역이 쓰인 지역에 갚을 포인트. */
    List<Settle> settlement(String tenant) {
        return db.query("SELECT source, used_at, SUM(points) FROM point_use WHERE source<>used_at AND ? IN (source, used_at) GROUP BY source, used_at ORDER BY source, used_at", (rs, n) -> new Settle(rs.getString(1), rs.getString(2), rs.getLong(3)), tenant);
    }
    void clear() { for (var t : List.of("point_use", "account_link", "account")) db.update("DELETE FROM " + t); }
}
