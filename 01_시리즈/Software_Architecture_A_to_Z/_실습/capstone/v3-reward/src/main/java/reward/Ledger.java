package reward;

import java.util.*;
import javax.sql.DataSource;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 지급 원장. 차례 확인, 수신, 지급, 지갑 순번을 한 트랜잭션에서 해요. */
@Component
class Ledger {
    enum Result { POSTED, SEEN_EVENT, ALREADY_PAID }
    record Line(String rental, String purpose, String rider, String fact, String policy, int points, int seq) { }
    record Answer(Result result, Line line) { }
    static class NotMyTurn extends RuntimeException { }
    static class Conflict extends RuntimeException { }

    private static final RowMapper<Line> LINE = (rs, n) -> new Line(rs.getString("rental_id"), rs.getString("purpose"), rs.getString("rider"), rs.getString("fact"), rs.getString("policy"), rs.getInt("points"), rs.getInt("seq"));
    private final JdbcTemplate db; private final TransactionTemplate tx; private final Policy policy;
    Ledger(DataSource ds, Policy policy) { db = new JdbcTemplate(ds); tx = new TransactionTemplate(new DataSourceTransactionManager(ds)); this.policy = policy; }

    //#region post
    Answer post(Returned e) {
        return tx.execute(status -> {
            // 옛 차례의 부탁은 받지 않아요. 넘기는 일과 한 줄로 서요
            var mine = db.queryForList("SELECT 1 FROM turn WHERE tenant=? AND mine AND epoch=? FOR UPDATE", e.tenant(), e.epoch());
            if (mine.isEmpty()) throw new NotMyTurn();
            var seen = db.queryForList("SELECT fact FROM inbox WHERE tenant=? AND event_id=?", String.class, e.tenant(), e.eventId());
            if (!seen.isEmpty()) return new Answer(Result.SEEN_EVENT, same(seen.get(0), e));
            db.update("INSERT INTO inbox VALUES(?,?,?,?)", e.tenant(), e.eventId(), e.rentalId(), e.fact());
            if (paid(e).isPresent()) return new Answer(Result.ALREADY_PAID, same(paid(e).get().fact(), e));
            var q = policy.quote(e.returnedAt());
            write(e.tenant(), new Line(e.rentalId(), "RETURN", e.rider(), e.fact(), q.policy(), q.points(), 0), "HERE");
            return new Answer(Result.POSTED, paid(e).get());
        });
    }
    //#endregion
    private Line same(String known, Returned e) { if (!known.equals(e.fact())) throw new Conflict(); return paid(e).orElseThrow(Conflict::new); }
    private Optional<Line> paid(Returned e) { return db.query("SELECT * FROM ledger WHERE tenant=? AND rental_id=? AND purpose='RETURN'", LINE, e.tenant(), e.rentalId()).stream().findFirst(); }

    /** 지갑마다 1, 2, 3 … 순번을 붙여요. */
    private void write(String tenant, Line l, String origin) {
        db.update("INSERT INTO wallet VALUES(?,?,0) ON CONFLICT DO NOTHING", tenant, l.rider());
        db.update("UPDATE wallet SET seq=seq+1 WHERE tenant=? AND rider=?", tenant, l.rider());
        int seq = db.queryForObject("SELECT seq FROM wallet WHERE tenant=? AND rider=?", Integer.class, tenant, l.rider());
        db.update("INSERT INTO ledger VALUES(?,?,?,?,?,?,?,?,?)", tenant, l.rental(), l.purpose(), l.rider(), l.fact(), l.policy(), l.points(), seq, origin);
    }
    //#region turn
    /** 차례를 받거나 내려놓아요. 받을 때는 이미 준 기록을 먼저 넣어요. 같은 부탁이 또 와도 돼요. */
    List<Line> turn(String tenant, boolean mine, int epoch, List<Line> handed) {
        return tx.execute(status -> {
            db.update("INSERT INTO turn VALUES(?,FALSE,0) ON CONFLICT DO NOTHING", tenant);
            int now = db.queryForObject("SELECT epoch FROM turn WHERE tenant=? FOR UPDATE", Integer.class, tenant);
            if (epoch < now) throw new NotMyTurn();               // 늦게 온 옛 부탁
            for (var l : handed)
                if (db.queryForList("SELECT 1 FROM ledger WHERE tenant=? AND rental_id=? AND purpose=?", tenant, l.rental(), l.purpose()).isEmpty()) write(tenant, l, "HANDED");
            db.update("UPDATE turn SET mine=?, epoch=? WHERE tenant=?", mine, epoch, tenant);
            return lines(tenant);
        });
    }
    //#endregion
    List<Line> lines(String tenant) { return db.query("SELECT * FROM ledger WHERE tenant=? ORDER BY rider, seq", LINE, tenant); }
    List<Line> changes(String tenant, String rider) { return db.query("SELECT * FROM ledger WHERE tenant=? AND rider=? ORDER BY seq", LINE, tenant, rider); }
    int here(String tenant) { return db.queryForObject("SELECT COUNT(*) FROM ledger WHERE tenant=? AND origin='HERE'", Integer.class, tenant); }
    void reset() { for (var t : List.of("ledger", "inbox", "wallet", "turn")) db.update("DELETE FROM " + t); }
}
