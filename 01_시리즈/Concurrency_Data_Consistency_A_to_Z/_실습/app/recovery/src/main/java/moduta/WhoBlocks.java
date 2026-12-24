package moduta;

import static moduta.Db.*;

import java.util.concurrent.*;

/** 대여가 느려요. DB에게 "누가 누구를 막고 있나"를 직접 물어요. */
class WhoBlocks {
    static final String HOLD = "UPDATE bike SET version_no = version_no + 1 WHERE tenant_id = 'A' AND bike_id = 'B17'";
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("schema.sql");
            try (var a = TwoPhase.open(db.name); var b = TwoPhase.open(db.name); var pool = Executors.newSingleThreadExecutor()) {
                a.setAutoCommit(false); TwoPhase.run(a, HOLD);                                   // A는 바꾸고 커밋을 안 함
                var waiting = pool.submit(() -> { TwoPhase.run(b, HOLD); return null; }); Thread.sleep(1500);
                say("%s", (db.name.equals("mysql") ? mysql(db) : postgres(db)).replace("" + pid(a, db), "A").replace("" + pid(db), "B")); a.rollback(); waiting.get(5, TimeUnit.SECONDS);
            }
        });
    }
    private static long lastWaiting;
    static long pid(java.sql.Connection c, Db db) throws Exception { try (var s = c.createStatement(); var r = s.executeQuery(db.name.equals("mysql") ? "SELECT CONNECTION_ID()" : "SELECT pg_backend_pid()")) { r.next(); return r.getLong(1); } }
    static long pid(Db db) { return lastWaiting; }
    static String mysql(Db db) {
        // #region mysql
        return db.jdbc.sql("""
                SELECT waiting_pid, blocking_pid, wait_age_secs, waiting_query,
                       (SELECT command FROM information_schema.processlist
                        WHERE id = blocking_pid) AS blocker_is
                FROM sys.innodb_lock_waits
                """)
        // #endregion
                .query((r, i) -> { lastWaiting = r.getLong(1); return "기다리는 연결 " + r.getLong(1) + ", 막은 연결 " + r.getLong(2) + "(지금 하는 일 " + r.getString(5) + "), " + r.getInt(3) + "초째"; }).single();
    }
    static String postgres(Db db) {
        // #region postgres
        return db.jdbc.sql("""
                SELECT w.pid, b.pid, now() - w.query_start AS waited, b.state
                FROM pg_stat_activity w
                JOIN pg_stat_activity b ON b.pid = ANY (pg_blocking_pids(w.pid))
                WHERE w.wait_event_type = 'Lock'
                """)
        // #endregion
                .query((r, i) -> { lastWaiting = r.getLong(1); return "기다리는 연결 " + r.getLong(1) + ", 막은 연결 " + r.getLong(2) + "(지금 하는 일 " + r.getString(4) + ")"; }).single();
    }
}
