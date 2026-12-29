import java.sql.*;
import java.util.*;

/** 대여 승인의 핵심이에요. 올바른 구현 하나와, 표를 하나 줄인 구현이 있어요. 틀린 구현은 Broken.java에 있어요. */
class Approve {
    interface Way { Pebble.Result approve(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException; }
    static final Map<String, Way> MODES = Map.of("right", Approve::right, "two-tables", Approve::twoTables,
            "read-then-write", Broken::readThenWrite, "jvm-lock", Broken::jvmLock, "no-key", Broken::noKey, "two-commits", Broken::twoCommits);

    static int run(Connection c, String sql, Object... args) throws SQLException {
        try (var s = c.prepareStatement(sql)) { for (int i = 0; i < args.length; i++) s.setObject(i + 1, args[i]); return s.executeUpdate(); }
    }
    static List<String> row(Connection c, String sql, Object... args) throws SQLException {        // 첫 줄만 읽어요. 없으면 null
        try (var s = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) s.setObject(i + 1, args[i]);
            try (var r = s.executeQuery()) {
                if (!r.next()) return null;
                var out = new ArrayList<String>(); for (int i = 1; i <= r.getMetaData().getColumnCount(); i++) out.add(r.getString(i)); return out;
            }
        }
    }

    // region right
    static Pebble.Result right(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
        c.setAutoCommit(false);
        // 이 부탁을 처음 받았나? 같은 키가 처리 중이면 그 트랜잭션이 끝날 때까지 여기서 기다려요
        int first = t.span("멱등", () -> run(c, """
                insert into idempotency_record values (?, ?, 'APPROVE', ?, jsonb_build_object('bike_id', ?::text))
                on conflict do nothing""", q.tenant(), q.user(), q.key(), q.bike()));
        if (first == 0) return again(c, q);
        // region win
        // 아직 AVAILABLE일 때만 바꿔요. 바뀐 줄이 0이면 누가 먼저 가져간 거예요
        int won = t.span("자전거", () -> run(c, """
                update bike set status = 'HELD', version = version + 1
                where tenant_id = ? and bike_id = ? and status = 'AVAILABLE'""",
                q.tenant(), q.bike()));
        if (won == 0) {                                     // 멱등 기록도 함께 사라져요
            c.rollback();
            return Pebble.Result.no(409, "BIKE_UNAVAILABLE");
        }
        // endregion win
        // 승인 기록, 다시 보낼 결과, 알릴 일까지가 한 묶음이에요
        var saved = t.span("승인", () -> row(c, """
                insert into rental_approval (tenant_id, bike_id, user_id) values (?, ?, ?)
                returning approval_id, pg_current_xact_id()""", q.tenant(), q.bike(), q.user()));
        run(c, """
                update idempotency_record set approval_id = ?::bigint
                where (tenant_id, user_id, operation, idem_key) = (?, ?, 'APPROVE', ?)""", saved.get(0), q.tenant(), q.user(), q.key());
        run(c, "insert into outbox (kind, tenant_id, bike_id, request_id) values ('BIKE_HELD', ?, ?, ?)", q.tenant(), q.bike(), q.id());
        t.span("커밋", () -> { c.commit(); return null; });
        return Pebble.Result.held(Long.parseLong(saved.get(0)), q.bike(), "새 승인, 트랜잭션 " + saved.get(1));   // 커밋이 끝난 뒤에만 성공이라고 말해요
    }

    static Pebble.Result again(Connection c, Pebble.Request q) throws SQLException {
        var old = row(c, """
                select request ->> 'bike_id', approval_id from idempotency_record
                where (tenant_id, user_id, operation, idem_key) = (?, ?, 'APPROVE', ?)""", q.tenant(), q.user(), q.key());
        c.commit();
        return old.get(0).equals(q.bike()) ? Pebble.Result.held(Long.parseLong(old.get(1)), q.bike(), "저장해 둔 결과")
                                           : Pebble.Result.no(409, "KEY_REUSED");
    }
    // endregion

    // region find
    /** 결과 조회. 404는 '아직 커밋된 승인이 없다'일 뿐, '실패했다'가 아니에요.
        처리 중일 수도 있어요 */
    static Pebble.Result find(Connection c, Pebble.Request q) throws SQLException {
        var r = row(c, """
                select a.approval_id, a.bike_id
                from idempotency_record i join rental_approval a using (approval_id)
                where (i.tenant_id, i.user_id, operation, i.idem_key) = (?, ?, 'APPROVE', ?)""",
                q.tenant(), q.user(), q.key());
        if (r == null) return Pebble.Result.no(404, "NOT_FOUND");
        var held = Pebble.Result.held(Long.parseLong(r.get(0)), r.get(1), "");
        return new Pebble.Result(200, held.body(), "조회");
    }
    // endregion

    // region two-tables
    /** 성공만 기억한다면 승인 기록이 곧 멱등 기록이에요. 표가 하나 줄어요 */
    static Pebble.Result twoTables(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
        c.setAutoCommit(false);
        var saved = t.span("멱등", () -> row(c, """
                insert into rental_approval (tenant_id, bike_id, user_id, idem_key) values (?, ?, ?, ?)
                on conflict do nothing returning approval_id""", q.tenant(), q.bike(), q.user(), q.key()));
        if (saved == null) {                                   // 같은 키이거나, 이미 누가 빌린 자전거예요
            var old = row(c, "select approval_id, bike_id from rental_approval where (tenant_id, user_id, idem_key) = (?, ?, ?)",
                    q.tenant(), q.user(), q.key());
            c.commit();
            if (old == null) return Pebble.Result.no(409, "BIKE_UNAVAILABLE");
            if (!old.get(1).equals(q.bike())) return Pebble.Result.no(409, "KEY_REUSED");
            return Pebble.Result.held(Long.parseLong(old.get(0)), q.bike(), "저장해 둔 결과");
        }
        int won = t.span("자전거", () -> run(c, """
                update bike set status = 'HELD', version = version + 1
                where tenant_id = ? and bike_id = ? and status = 'AVAILABLE'""", q.tenant(), q.bike()));
        if (won == 0) { c.rollback(); return Pebble.Result.no(409, "BIKE_UNAVAILABLE"); }
        t.span("커밋", () -> { c.commit(); return null; });
        return Pebble.Result.held(Long.parseLong(saved.get(0)), q.bike(), "새 승인");
    }
    // endregion
}
