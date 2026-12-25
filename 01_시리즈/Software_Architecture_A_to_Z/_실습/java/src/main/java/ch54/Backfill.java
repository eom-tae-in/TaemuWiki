package ch54;

import static kit.Kit.*;

import java.sql.Connection;

/** 옛 표 1,000줄을 새 표로 100줄씩 복사해요. 복사하는 동안에도 옛 표는 계속 바뀌어요. */
public class Backfill {
    static final String T = "(id int PRIMARY KEY, balance int, ver int)";
    static void fresh(Connection db) { sql(db, "DROP SCHEMA IF EXISTS s54 CASCADE", "CREATE SCHEMA s54", "CREATE TABLE s54.old" + T, "CREATE TABLE s54.neu" + T, "CREATE TABLE s54.log(n int GENERATED ALWAYS AS IDENTITY, id int, balance int, ver int)", "INSERT INTO s54.old SELECT i, 1000, 1 FROM generate_series(1, 1000) i"); }
    enum How { 복사만, 두_곳에_씀, 번호를_봄 }
    //#region copy
    /** 한 묶음을 읽고, 조금 뒤에 새 표에 넣어요. */
    static String copy(boolean checkVersion) {
        return "INSERT INTO s54.neu SELECT id, balance, ver FROM s54.page"
                + " ON CONFLICT (id) DO UPDATE"
                + " SET balance = excluded.balance, ver = excluded.ver"
                + (checkVersion ? " WHERE neu.ver < excluded.ver" : "");
    }
    //#endregion
    /** 이용자 한 명의 잔액이 바뀌었어요. */
    static void change(Connection db, How how, int id) {
        write(db, "INSERT INTO s54.old VALUES(?, 1300, 1) ON CONFLICT (id) DO UPDATE SET balance = old.balance + 300, ver = old.ver + 1", id);
        if (how != How.복사만) write(db, "INSERT INTO s54.neu SELECT * FROM s54.old WHERE id = ? ON CONFLICT (id) DO UPDATE SET balance = excluded.balance, ver = excluded.ver WHERE neu.ver < excluded.ver", id);
    }
    static void run(Connection db, How how) {
        fresh(db);
        for (int from = 1; from <= 1000; from += 100) {
            sql(db, "DROP TABLE IF EXISTS s54.page", "CREATE TABLE s54.page AS SELECT * FROM s54.old WHERE id BETWEEN %d AND %d".formatted(from, from + 99));
            change(db, how, from + 5);                             // 읽은 뒤, 넣기 전에 바뀜
            if (from > 100) change(db, how, from - 50);            // 이미 복사한 줄이 바뀜
            if (from == 501) change(db, how, 1001);                // 새 이용자. 마지막 묶음의 바깥이에요
            sql(db, copy(how == How.번호를_봄));
        }
        String same = one(db, "SELECT (SELECT count(*) FROM s54.old) || ' / ' || (SELECT count(*) FROM s54.neu)");
        //#region compare
        String missing = one(db, """
                SELECT count(*) FROM s54.old o LEFT JOIN s54.neu n USING (id)
                WHERE n.id IS NULL""");
        String stale = one(db, """
                SELECT count(*) FROM s54.old o JOIN s54.neu n USING (id)
                WHERE o.balance <> n.balance""");
        //#endregion
        row(new int[]{38, 16, 10, 12}, how.name().replace('_', ' '), same, missing + "줄", stale + "줄");
    }
    public static void main(String[] args) {
        try (var db = pg()) { row(new int[]{38, 16, 10, 12}, "방법", "옛 표 / 새 표", "빠짐", "옛 값"); for (var how : How.values()) run(db, how); sql(db, "DROP SCHEMA s54 CASCADE"); } catch (java.sql.SQLException e) { throw new IllegalStateException(e); }
    }
}
