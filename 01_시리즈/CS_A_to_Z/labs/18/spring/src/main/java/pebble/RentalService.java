package pebble;

import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RentalService {
    public record Approval(String approval_id, String bike_id, String state) {}
    public static class Refused extends RuntimeException { public Refused(String code) { super(code); } }

    private final JdbcClient db;
    RentalService(JdbcClient db) { this.db = db; }

    // region service
    /** 이 메서드가 끝나면 커밋, 예외가 나가면 롤백이에요. begin과 commit이 안 보일 뿐 자리는 그대로예요 */
    @Transactional
    public Approval approve(String tenant, String user, String key, String bike) {
        int first;
        try {
            first = db.sql("""
                    insert into idempotency_record values (?, ?, 'APPROVE', ?, jsonb_build_object('bike_id', ?::text))
                    on conflict do nothing""").params(tenant, user, key, bike).update();
        } catch (UncategorizedSQLException e) {                            // 앞 요청을 2초 기다렸는데 안 끝났어요(잠금 대기 초과, 55P03)
            throw "55P03".equals(e.getSQLException().getSQLState()) ? new Refused("IN_PROGRESS") : e;
        }
        if (first == 0) {
            var old = db.sql("""
                    select request ->> 'bike_id' as bike, approval_id as id from idempotency_record
                    where (tenant_id, user_id, operation, idem_key) = (?, ?, 'APPROVE', ?)""").params(tenant, user, key).query().singleRow();
            if (!bike.equals(old.get("bike"))) throw new Refused("KEY_REUSED");
            return new Approval("R" + old.get("id"), bike, "HELD");
        }
        // region win
        int won = db.sql("""
                update bike set status = 'HELD', version = version + 1
                where tenant_id = ? and bike_id = ? and status = 'AVAILABLE'""").params(tenant, bike).update();
        // 값을 돌려주면 안 돼요. 정상 종료로 보여서 멱등 기록만 커밋되고 말아요
        if (won == 0) throw new Refused("BIKE_UNAVAILABLE");
        // endregion win
        long id = db.sql("insert into rental_approval (tenant_id, bike_id, user_id) values (?, ?, ?) returning approval_id")
                .params(tenant, bike, user).query(Long.class).single();
        db.sql("""
                update idempotency_record set approval_id = ?
                where (tenant_id, user_id, operation, idem_key) = (?, ?, 'APPROVE', ?)""").params(id, tenant, user, key).update();
        return new Approval("R" + id, bike, "HELD");
    }
    // endregion
}
