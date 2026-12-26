package ch27;

import static kit.Kit.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;

/** 확인과 고치기 사이에 소속이 끝나요. 진짜 PostgreSQL 연결 셋으로 순서를 정해서 돌려요. */
public class CheckThenAct {
    static Connection boss, app, other;

    // #region ways
    /** 먼저 물어보고, 따로 고쳐요. */
    static final String CHECK = "SELECT active FROM membership "
            + "WHERE who = 'u1' AND tenant = 'A'";
    static final String PLAIN = "UPDATE rental SET requested = TRUE "
            + "WHERE tenant = 'A' AND rental_id = 'R1' AND owner = 'u1'";

    /** 고치는 문장 안에서 물어봐요. */
    static final String TOGETHER = PLAIN + " AND EXISTS (SELECT 1 "
            + "FROM membership m WHERE m.who = rental.owner "
            + "AND m.tenant = rental.tenant AND m.active)";

    /** 소속 줄을 잡아 둔 채 물어봐요. 내가 끝날 때까지 못 바꿔요. */
    static final String HOLD = CHECK + " AND active FOR SHARE";
    // #endregion

    static void fresh() {
        sql(boss, "DROP TABLE IF EXISTS rental", "DROP TABLE IF EXISTS membership", "CREATE TABLE membership (who text, tenant text, active boolean, PRIMARY KEY (who, tenant))", "CREATE TABLE rental (tenant text, rental_id text, owner text, requested boolean DEFAULT false, memo text, PRIMARY KEY (tenant, rental_id))",
                "INSERT INTO membership VALUES ('u1','A',true)", "INSERT INTO rental VALUES ('A','R1','u1')");
    }
    static void end() { write(boss, "UPDATE membership SET active = FALSE WHERE who = 'u1'"); }
    static String state() { return one(boss, "SELECT (SELECT CASE WHEN requested THEN '적힘' ELSE '안 적힘' END FROM rental)"); }
    static Future<String> later(Callable<Object> work) { return CompletableFuture.supplyAsync(() -> attempt(work)); }
    /** 그 연결이 잠금을 기다리는지 볼 때까지 기다려요. */
    static boolean waiting(int pid) { for (int i = 0; i < 100; i++) { if ("Lock".equals(one(boss, "SELECT wait_event_type FROM pg_stat_activity WHERE pid = ?", pid))) return true; nap(20); } return false; }

    public static void main(String[] args) throws Exception {
        boss = pg(); app = pg(); other = pg(); int appPid = Integer.parseInt(one(app, "SELECT pg_backend_pid()")), bossless = Integer.parseInt(one(other, "SELECT pg_backend_pid()")); int[] w = {46, 20, 10};
        row(w, "소속을 끝낸 때", "고친 줄", "반납 요청");

        fresh(); String ok = one(app, CHECK); end(); int n = ok.equals("t") ? write(app, PLAIN) : 0; row(w, "따로 확인하고, 고치기 직전에 끝냄", n + "줄", state());
        fresh(); end(); row(w, "한 문장으로, 고치기 전에 끝냄", write(app, TOGETHER) + "줄", state());

        // 대여 줄을 다른 거래가 잡고 있는 동안 소속이 끝나요
        fresh(); other.setAutoCommit(false); write(other, "UPDATE rental SET memo = '점검' WHERE rental_id = 'R1'");
        var run = later(() -> write(app, TOGETHER)); boolean stuck = waiting(appPid); end(); other.commit(); String got = run.get(); row(w, "한 문장으로, 줄이 잠겨 기다리는 사이에 끝냄", got + "줄" + (stuck ? "" : " (안 기다림)"), state());

        // 같은 일을 격리 수준을 올려서
        fresh(); write(other, "UPDATE rental SET memo = '점검' WHERE rental_id = 'R1'"); app.setAutoCommit(false); app.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        var strict = later(() -> write(app, TOGETHER) + "줄"); waiting(appPid); end(); other.commit(); String first = strict.get(); app.rollback(); String again = write(app, TOGETHER) + "줄"; app.rollback(); app.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        row(w, "같은 상황, REPEATABLE READ", (first.contains("could not serialize") ? "실패(40001)" : first), state()); row(w, "  처음부터 다시 함", again, state());

        // 소속 줄을 먼저 잡으면 끝내는 쪽이 기다려요
        fresh(); String held = one(app, HOLD); other.setAutoCommit(true);
        var ending = later(() -> write(other, "UPDATE membership SET active = FALSE WHERE who = 'u1'")); boolean waits = waiting(bossless); int m = held == null ? 0 : write(app, PLAIN); app.commit(); ending.get();
        row(w, "소속을 잡고 확인한 뒤에 끝내려 함", m + "줄", state()); String after = one(app, HOLD); app.commit();
        say(""); say("끝내는 쪽이 기다렸나: %s / 그다음 요청의 확인: %s", waits ? "예, 앞의 반납이 끝난 뒤에 끝남" : "아니요", after == null ? "소속 없음" : "소속 있음");

        fresh(); app.setAutoCommit(false); other.setAutoCommit(false); write(other, "UPDATE membership SET active = FALSE WHERE who = 'u1'"); var ask = later(() -> { String r = one(app, HOLD); return r == null ? "0줄" : write(app, PLAIN) + "줄"; }); boolean askWaits = waiting(appPid); other.commit(); say("끝내기가 먼저 시작했을 때 반납: %s(%s)", ask.get(), askWaits ? "기다렸다가 새 값을 봄" : "안 기다림"); app.commit();
        for (var c : new Connection[]{boss, app, other}) c.close();
    }
}
