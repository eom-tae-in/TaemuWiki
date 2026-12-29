import java.sql.*;

/** 일부러 틀리게 만든 구현 네 가지예요. 시험이 정말 잡아내는지 보려고 있어요. 이 중 무엇도 실제로 쓰면 안 돼요. */
class Broken {
    static final Object LOCK = new Object();

    // region broken
    /** 읽고 나서 쓰기: 먼저 읽고 나중에 써요. 읽기와 쓰기 사이에 다른 요청이 끼어들 수 있어요 */
    static Pebble.Result readThenWrite(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
        c.setAutoCommit(false);
        if (claim(c, q, t) == 0) return Approve.again(c, q);
        if (!Approve.row(c, "select status from bike where tenant_id = ? and bike_id = ?", q.tenant(), q.bike()).get(0).equals("AVAILABLE")) { c.rollback(); return Pebble.Result.no(409, "BIKE_UNAVAILABLE"); }
        t.span("자전거", () -> Approve.run(c, "update bike set status = 'HELD', version = version + 1 where tenant_id = ? and bike_id = ?", q.tenant(), q.bike()));   // 조건이 없어요
        return finish(c, q, t, true);
    }
    /** 자바 락: 위의 메서드를 synchronized로 감쌌어요. 같은 프로세스 안의 스레드끼리만 막아 줘요 */
    static Pebble.Result jvmLock(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
        synchronized (LOCK) { return readThenWrite(c, q, t); }
    }
    /** 멱등 기록 없음: 멱등 키를 받기만 하고 기록하지 않아요 */
    static Pebble.Result noKey(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
        c.setAutoCommit(false);
        if (hold(c, q, t) == 0) { c.rollback(); return Pebble.Result.no(409, "BIKE_UNAVAILABLE"); }
        return finish(c, q, t, false);
    }
    /** 커밋을 둘로 나눔: 자전거를 먼저 커밋하고, 승인 기록은 다음 트랜잭션에 남겨요 */
    static Pebble.Result twoCommits(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
        c.setAutoCommit(true);
        if (Approve.find(c, q).status() == 200) { c.setAutoCommit(false); return Approve.again(c, q); }
        if (hold(c, q, t) == 0) return Pebble.Result.no(409, "BIKE_UNAVAILABLE");  // 첫 번째 커밋: 자전거
        c.setAutoCommit(false);
        claim(c, q, t);
        return finish(c, q, t, true);                                              // 두 번째 커밋: 승인 기록
    }
    // endregion

    static int claim(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
        return t.span("멱등", () -> Approve.run(c, "insert into idempotency_record values (?, ?, 'APPROVE', ?, jsonb_build_object('bike_id', ?::text)) on conflict do nothing", q.tenant(), q.user(), q.key(), q.bike()));
    }
    static int hold(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
        return t.span("자전거", () -> Approve.run(c, "update bike set status = 'HELD', version = version + 1 where tenant_id = ? and bike_id = ? and status = 'AVAILABLE'", q.tenant(), q.bike()));
    }
    static Pebble.Result finish(Connection c, Pebble.Request q, Pebble.Trace t, boolean remember) throws SQLException, InterruptedException {
        var saved = t.span("승인", () -> Approve.row(c, "insert into rental_approval (tenant_id, bike_id, user_id) values (?, ?, ?) returning approval_id", q.tenant(), q.bike(), q.user()));
        if (remember) Approve.run(c, "update idempotency_record set approval_id = ?::bigint where (tenant_id, user_id, operation, idem_key) = (?, ?, 'APPROVE', ?)", saved.get(0), q.tenant(), q.user(), q.key());
        t.span("커밋", () -> { c.commit(); return null; });
        return Pebble.Result.held(Long.parseLong(saved.get(0)), q.bike(), "새 승인");
    }
}
