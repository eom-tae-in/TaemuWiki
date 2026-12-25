package ch26;

import static kit.Kit.*;

import java.sql.Connection;

/** 반납과 보낼 일을 따로 커밋한 판과 함께 커밋한 판에서, 사이에 프로그램을 멈춰요. PostgreSQL. */
public class SplitCommit {
    public static void main(String[] args) throws Exception {
        int[] w = {18, 12, 12}; row(w, "커밋하는 방법", "반납", "보낼 일", "나중에 보낼 수 있나");
        for (boolean split : new boolean[]{true, false}) {
            try (var db = pg()) { sql(db, "DROP TABLE IF EXISTS rental, outbox", "CREATE TABLE rental(id text PRIMARY KEY, closed boolean)", "CREATE TABLE outbox(rental_id text PRIMARY KEY)", "INSERT INTO rental VALUES('R1', false)"); }
            var db = pg(); if (split) twice(db); else once(db);
            db.close();                                       // 커밋하지 않은 일은 여기서 사라져요
            try (var eye = pg()) { boolean closed = one(eye, "SELECT closed FROM rental").equals("t"); int left = Integer.parseInt(one(eye, "SELECT count(*) FROM outbox")); row(w, split ? "따로 두 번" : "함께 한 번", closed ? "반납됨" : "타는 중", left + "건", closed && left == 0 ? "아니요. 아무도 몰라요" : closed ? "네" : "다시 반납하면 돼요"); }
        }
    }
    //#region split
    static void twice(Connection db) {               // 저장할 때마다 커밋돼요
        sql(db, "UPDATE rental SET closed = true WHERE id = 'R1'");
        stopHere();
    }

    static void once(Connection db) throws Exception {
        db.setAutoCommit(false);
        sql(db, "UPDATE rental SET closed = true WHERE id = 'R1'");
        stopHere();
    }
    //#endregion
    /** 여기서 프로그램이 멈췄다고 쳐요. 보낼 일은 아직 못 적었어요. */
    static void stopHere() { }
}
