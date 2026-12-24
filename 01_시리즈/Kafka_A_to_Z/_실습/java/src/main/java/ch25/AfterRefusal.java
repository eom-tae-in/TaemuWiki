package ch25;

import static lab.Lab.*;

import java.sql.*;
import lab.Pg;

/** PostgreSQL에서 고유 키가 거절한 다음, 같은 트랜잭션에서 무엇을 할 수 있는지 봐요. */
public class AfterRefusal {
    static final String INSERT = "INSERT INTO payout VALUES ('A', 'R1', 'RETURN', 'U1', 200, 'E2')", LOOK = "SELECT event_id FROM payout";

    public static void main(String[] args) throws Exception {
        try (var pg = new Pg("refusal", "rewards")) {
            pg.run(INSERT.replace("E2", "E1"));
            say("그냥 INSERT");
            try (var db = begin(pg)) { say("  넣기 → %s", tryIt(() -> Pg.run(db, INSERT))); say("  이어서 조회 → %s", tryIt(() -> Pg.rows(db, LOOK))); }
            say("SAVEPOINT를 찍고 INSERT");
            try (var db = begin(pg)) { var here = db.setSavepoint(); say("  넣기 → %s", tryIt(() -> Pg.run(db, INSERT))); db.rollback(here); say("  이어서 조회 → %s", tryIt(() -> Pg.rows(db, LOOK))); }
            say("ON CONFLICT DO NOTHING");
            try (var db = begin(pg)) { say("  넣기 → %s줄", tryIt(() -> Pg.run(db, INSERT + " ON CONFLICT DO NOTHING"))); say("  이어서 조회 → %s", tryIt(() -> Pg.rows(db, LOOK))); }
            say("REPEATABLE READ에서, 내가 시작한 뒤에 남이 지급했다면");
            try (var db = begin(pg)) {
                db.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
                Pg.rows(db, "SELECT 1 FROM payout");                                          // 여기서 사진을 찍어요
                pg.run(INSERT.replace("R1", "R2"));                                          // 그 뒤에 남이 지급하고 커밋
                say("  넣기 → %s", tryIt(() -> Pg.run(db, INSERT.replace("R1", "R2") + " ON CONFLICT DO NOTHING")));
            }
        }
    }
    static Connection begin(Pg pg) throws SQLException { var c = pg.open(); c.setAutoCommit(false); return c; }
    static String tryIt(java.util.concurrent.Callable<?> work) {
        try { return String.valueOf(work.call()); } catch (SQLException e) { return e.getSQLState() + " " + e.getMessage().lines().findFirst().orElse("").replaceAll("^ERROR: |\"", ""); } catch (Exception e) { return e.toString(); }
    }
}
