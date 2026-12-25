package ch27;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.concurrent.CompletableFuture;

/** 다시 해 볼 만한 실패와 다시 해도 같은 실패를 PostgreSQL이 주는 번호로 갈라요. */
public class WhichRetry {
    public static void main(String[] args) throws Exception {
        int[] w = {30, 10, 14}; row(w, "일부러 만든 실패", "번호", "다시 하면", "까닭");
        try (var a = pg(); var b = pg()) {
            sql(a, "DROP TABLE IF EXISTS spot", "CREATE TABLE spot(id int PRIMARY KEY, bikes int CHECK (bikes >= 0))", "INSERT INTO spot VALUES(1, 5), (2, 5)");
            row(w, "서로 거꾸로 잠금", deadlock(a, b), again(b, "UPDATE spot SET bikes = bikes WHERE id = 1"), "교착. 한쪽이 희생됨");
            row(w, "같은 줄을 엄격한 격리로 고침", serial(a, b), again(b, "UPDATE spot SET bikes = bikes WHERE id = 1"), "앞사람이 먼저 바꿈");
            row(w, "잠금을 0.3초만 기다림", timeout(a, b), again(b, "UPDATE spot SET bikes = bikes WHERE id = 1"), "앞사람이 오래 쥠");
            row(w, "자전거를 음수로", state(b, "UPDATE spot SET bikes = -1 WHERE id = 1"), again(b, "UPDATE spot SET bikes = -1 WHERE id = 1"), "규칙을 어김");
            row(w, "같은 번호를 또 넣음", state(b, "INSERT INTO spot VALUES(1, 0)"), again(b, "INSERT INTO spot VALUES(1, 0)"), "먼저 온 것을 읽어야 함");
        }
    }
    static String deadlock(Connection a, Connection b) throws Exception {
        a.setAutoCommit(false); b.setAutoCommit(false); sql(b, "SET LOCAL deadlock_timeout = '100ms'"); sql(a, "SET LOCAL deadlock_timeout = '5s'");
        sql(a, "UPDATE spot SET bikes = 4 WHERE id = 1"); sql(b, "UPDATE spot SET bikes = 4 WHERE id = 2");
        var first = CompletableFuture.runAsync(() -> sql(a, "UPDATE spot SET bikes = 4 WHERE id = 2")); nap(200);
        String s = state(b, "UPDATE spot SET bikes = 4 WHERE id = 1"); b.rollback(); first.get(); a.commit(); a.setAutoCommit(true); b.setAutoCommit(true); return s;
    }
    static String serial(Connection a, Connection b) throws Exception {
        b.setAutoCommit(false); sql(b, "SET TRANSACTION ISOLATION LEVEL REPEATABLE READ"); one(b, "SELECT bikes FROM spot WHERE id = 1"); sql(a, "UPDATE spot SET bikes = 3 WHERE id = 1");
        String s = state(b, "UPDATE spot SET bikes = bikes - 1 WHERE id = 1"); b.rollback(); b.setAutoCommit(true); return s;
    }
    static String timeout(Connection a, Connection b) throws Exception {
        a.setAutoCommit(false); sql(a, "UPDATE spot SET bikes = 2 WHERE id = 1"); sql(b, "SET lock_timeout = '300ms'"); String s = state(b, "UPDATE spot SET bikes = 1 WHERE id = 1"); a.rollback(); a.setAutoCommit(true); sql(b, "RESET lock_timeout"); return s;
    }
    static String state(Connection c, String sql) { try { sql(c, sql); return "성공"; } catch (Sql e) { return e.state; } }
    static String again(Connection c, String sql) { return state(c, sql).equals("성공") ? "됨" : "또 실패"; }
}
