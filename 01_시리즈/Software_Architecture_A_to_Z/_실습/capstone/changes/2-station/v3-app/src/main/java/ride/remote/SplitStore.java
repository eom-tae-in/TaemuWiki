package ride.remote;

import java.util.*;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import ride.remote.RewardClient.*;
import ride.rental.RentalReturned;
import ride.rewards.ConflictingFact;

/** 분리하면서 대여 앱에 생긴 표 셋. 옛 원장과 같은 DB에 있어서, 차례 확인과 옛 지급이 한 커밋이에요. */
@Component
class SplitStore {
    record Owner(String who, int epoch) { }
    static final RowMapper<Line> CHANGE = (rs, n) -> new Line(rs.getString("rental_id"), rs.getString("purpose"), rs.getString("rider"), null, rs.getString("policy"), rs.getInt("points"), rs.getInt("seq"));
    final JdbcTemplate db; private final TransactionTemplate tx;

    SplitStore(@Qualifier("rewardDb") DataSource ds) {
        DatabasePopulatorUtils.execute(new ResourceDatabasePopulator(new ClassPathResource("split.sql")), ds);
        db = new JdbcTemplate(ds); tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    }
    <T> T in(Supplier<T> work) { return tx.execute(s -> work.get()); }

    /** 차례의 줄을 잠가요. 옮기는 일과 지급하는 일이 한 줄로 서요. */
    Owner lock(String tenant) {
        db.update("INSERT INTO reward_owner VALUES(?,'LOCAL',1) ON CONFLICT DO NOTHING", tenant);
        return db.queryForObject("SELECT owner, epoch FROM reward_owner WHERE tenant=? FOR UPDATE", (rs, n) -> new Owner(rs.getString(1), rs.getInt(2)), tenant);
    }
    void owner(String tenant, String who, int epoch) { db.update("UPDATE reward_owner SET owner=?, epoch=? WHERE tenant=?", who, epoch, tenant); }

    /** 준 것은 지갑의 변경으로, 주지 않은 것은 까닭으로 적어 둬요. */
    void learn(RentalReturned e, Answer a) {
        db.update("DELETE FROM reward_unpaid WHERE tenant=? AND rental_id=?", e.tenant(), e.rentalId());
        if (a.line() != null) learn(e.tenant(), a.line());
        else db.update("INSERT INTO reward_unpaid(tenant,rental_id,why,policy_version) VALUES(?,?,?,?)", e.tenant(), e.rentalId(), a.status(), a.policy());
    }
    void replaceView(String tenant, java.util.List<Line> lines) { db.update("DELETE FROM wallet_change WHERE tenant=?", tenant); lines.forEach(l -> learn(tenant, l)); }
    void learn(String tenant, Line l) {
        int added = db.update("INSERT INTO wallet_change VALUES(?,?,?,?,?,?,?) ON CONFLICT DO NOTHING", tenant, l.rider(), l.seq(), l.rental(), l.purpose(), l.policy(), l.points());
        if (added == 0 && !db.queryForObject("SELECT rental_id FROM wallet_change WHERE tenant=? AND rider=? AND seq=?", String.class, tenant, l.rider(), l.seq()).equals(l.rental())) throw new ConflictingFact("같은 지갑 순번에 다른 지급이 왔어요");
    }
}
