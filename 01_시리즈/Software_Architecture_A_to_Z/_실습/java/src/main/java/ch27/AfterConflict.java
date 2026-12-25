package ch27;

import static kit.Kit.*;

import java.sql.Connection;

/** 두 소비자가 같은 지급 열쇠를 동시에 넣어요. 진 쪽이 그다음에 무엇을 해야 하는지 봐요. PostgreSQL. */
public class AfterConflict {
    static final String PAY = "INSERT INTO ledger VALUES('A', 'R1', 'RETURN', 200)", LOOK = "SELECT points FROM ledger WHERE tenant='A' AND rental='R1' AND purpose='RETURN'";

    public static void main(String[] args) throws Exception {
        try (var a = pg(); var b = pg(); var eye = pg()) {
            sql(eye, "DROP TABLE IF EXISTS ledger, inbox", "CREATE TABLE ledger(tenant text, rental text, purpose text, points int, PRIMARY KEY(tenant, rental, purpose))", "CREATE TABLE inbox(event text PRIMARY KEY)");
            a.setAutoCommit(false); b.setAutoCommit(false);
            sql(a, "INSERT INTO inbox VALUES('E1')", PAY); say("가: E1을 받고 200점을 넣음 (커밋 전)");
            sql(b, "INSERT INTO inbox VALUES('E2')"); say("나: E2를 받음");
            var waiting = java.util.concurrent.CompletableFuture.supplyAsync(() -> state(b, PAY));
            nap(300); say("나: 같은 지급 열쇠를 넣음 → %s", waiting.isDone() ? waiting.get() : "가를 기다리는 중");
            a.commit(); say("가: 커밋"); say("나: 기다림이 끝남        → %s", waiting.get());
            say("나: 같은 트랜잭션에서 조회 → %s", state(b, LOOK));
            b.rollback(); say("나: 되돌림. E2를 받은 기록도 함께 사라짐: %s건", one(b, "SELECT count(*) FROM inbox WHERE event='E2'"));
            //#region again
            // 새 트랜잭션에서 처음부터: 받은 기록을 다시 쓰고, 지급은 먼저 찾아봐요
            sql(b, "INSERT INTO inbox VALUES('E2')");
            String paid = one(b, LOOK);
            //#endregion
            b.commit(); say("나: 새 트랜잭션에서 다시  → 이미 %s점 지급됨. 더하지 않음", paid);
            say("끝: 받은 기록 %s건, 원장 %s건", one(eye, "SELECT count(*) FROM inbox"), one(eye, "SELECT count(*) FROM ledger"));
        }
    }
    static String state(Connection c, String sql) { try { return sql.startsWith("SELECT") ? one(c, sql) : write(c, sql) + "줄"; } catch (Sql e) { return "오류 " + e.state; } }
}
