package ch34;

import static kit.Kit.*;

import java.sql.Connection;

/** "마지막에 본 번호 다음부터" 읽으면, 번호는 먼저 받고 커밋은 늦게 한 줄을 영영 못 봐요. PostgreSQL. */
public class LastSeen {
    static long last = 0;
    //#region poll
    static String byNumber(Connection db) {
        var got = rows(db,
                "SELECT id FROM outbox WHERE id > " + last + " ORDER BY id");
        if (!got.isEmpty()) last = Long.parseLong(got.getLast());
        return got.toString();
    }
    static String byFlag(Connection db) {
        var got = rows(db, "SELECT id FROM outbox WHERE NOT sent ORDER BY id");
        sql(db, "UPDATE outbox SET sent = true WHERE NOT sent");
        return got.toString();
    }
    //#endregion
    public static void main(String[] args) throws Exception {
        int[] w = {42, 18, 18}; row(w, "차례", "번호로 이어 읽기", "보냄 표시로 읽기"); String[][] cell = new String[4][2];
        for (int way = 0; way < 2; way++) try (var a = pg(); var b = pg(); var poll = pg()) {
            sql(poll, "DROP TABLE IF EXISTS outbox", "CREATE TABLE outbox(id bigserial PRIMARY KEY, sent boolean DEFAULT false)"); last = 0; boolean n = way == 0;
            a.setAutoCommit(false); sql(a, "INSERT INTO outbox DEFAULT VALUES");      // 1번을 받고 아직 커밋 안 함
            sql(b, "INSERT INTO outbox DEFAULT VALUES");                              // 2번을 받고 바로 커밋
            cell[0][way] = n ? byNumber(poll) : byFlag(poll);
            a.commit(); cell[1][way] = n ? byNumber(poll) : byFlag(poll);
            sql(b, "INSERT INTO outbox DEFAULT VALUES"); cell[2][way] = n ? byNumber(poll) : byFlag(poll);
        }
        row(w, "가가 1번을 받음(커밋 전), 나가 2번을 커밋", cell[0][0], cell[0][1]); row(w, "가가 1번을 커밋", cell[1][0] + (cell[1][0].equals("[]") ? " ← 놓침" : ""), cell[1][1]); row(w, "나가 3번을 커밋", cell[2][0], cell[2][1]);
        try (var db = pg()) { sql(db, "DROP TABLE outbox"); }
    }
}
