package bike.approval;

import bike.Bike;
import bike.outbox.Outbox;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

/** 대여 승인과 반납. 원본만 보고 정해요. Redis가 꺼져 있어도 여기서는 모르고, 몰라도 돼요. */
@Service
public class ApprovalService {
    public record Command(String tenant, String rider, String key, String bike) { }

    private final JdbcClient db; private final TransactionTemplate tx; private final Outbox outbox; private final Ids ids;
    public ApprovalService(JdbcClient db, TransactionTemplate tx, Outbox outbox, Ids ids) { this.db = db; this.tx = tx; this.outbox = outbox; this.ids = ids; }

    // #region approve
    public Answer approve(Command c) {
        if (!allowed(c)) return Answer.no(403, "NOT_YOUR_TENANT");   // 언제나 권한부터
        try {
            Answer first = tx.execute(status -> {
                Answer before = find(c);                    // 1. 이미 끝난 요청인가
                if (before != null) return before;
                Integer version = hold(c);                  // 2. 원본의 조건으로 바꾸기
                if (version == null) return null;
                Answer done = Answer.created(ids.next(), version);
                record(c, done);                            // 3. 승인 기록
                outbox.add(new Bike(c.tenant(), c.bike(), version, Bike.HELD));
                return done;                                // 4. 알릴 일까지 한 번에 커밋
            });
            if (first != null) return first;
        } catch (DuplicateKeyException sameRequest) { }     // 같은 요청이 먼저 끝났어요
        Answer before = tx.execute(status -> find(c));      // 5. 새 트랜잭션에서 다시 봐요
        return before != null ? before : Answer.no(409, "BIKE_UNAVAILABLE");
    }
    // #endregion

    // #region answer
    /** 화면에 줄 답이에요. 원본이 말이 없을 때 "안 됐어요"라고 거짓말하지 않아요. */
    public Answer answer(Command c) {
        try { return approve(c); }
        catch (CannotGetJdbcConnectionException | CannotCreateTransactionException e) {
            return Answer.no(503, "NOT_STARTED");       // 시작도 못 했어요. 아무것도 안 바뀌었어요
        } catch (DataAccessException | TransactionException e) {
            return Answer.no(504, "UNKNOWN");           // 됐는지 몰라요. 같은 번호로 다시 물어요
        }
    }
    // #endregion

    /** 반납. 내가 본 버전일 때만 돌려놓아요. 새 버전을 돌려주고, 이미 바뀌었으면 null이에요. */
    public Integer giveBack(String tenant, String bike, int heldVersion) {
        return tx.execute(status -> {
            int changed = db.sql("""
                    UPDATE bike SET bike_state = 'AVAILABLE', version_no = version_no + 1
                    WHERE tenant_id = ? AND bike_id = ? AND bike_state = 'HELD' AND version_no = ?
                    """).params(tenant, bike, heldVersion).update();
            if (changed == 0) return null;
            outbox.add(new Bike(tenant, bike, heldVersion + 1, Bike.AVAILABLE));
            return heldVersion + 1;
        });
    }

    boolean allowed(Command c) {
        return db.sql("SELECT COUNT(*) FROM rider WHERE tenant_id = ? AND rider_id = ?").params(c.tenant(), c.rider()).query(Integer.class).single() == 1;
    }

    // #region hold
    /** 빌릴 수 있을 때만 바꿔요. 바꾼 줄은 커밋할 때까지 나만 쥐고 있어요. */
    private Integer hold(Command c) {
        int changed = db.sql("""
                UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
                WHERE tenant_id = ? AND bike_id = ? AND bike_state = 'AVAILABLE'
                """).params(c.tenant(), c.bike()).update();
        if (changed == 0) return null;
        return db.sql("SELECT version_no FROM bike WHERE tenant_id = ? AND bike_id = ?")
                .params(c.tenant(), c.bike()).query(Integer.class).single();
    }
    // #endregion

    private Answer find(Command c) {
        return db.sql("""
                SELECT approval_id, held_version, bike_id FROM approval
                WHERE tenant_id = ? AND rider_id = ? AND operation_name = 'APPROVE' AND idem_key = ?
                """).params(c.tenant(), c.rider(), c.key())
                .query((r, n) -> r.getString(3).equals(c.bike()) ? Answer.created(r.getString(1), r.getInt(2)) : Answer.no(409, "KEY_REUSED"))
                .optional().orElse(null);
    }

    private void record(Command c, Answer a) {
        db.sql("INSERT INTO approval VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)").params(c.tenant(), a.id(), c.rider(), c.key(), c.bike(), a.version()).update();
    }
}
