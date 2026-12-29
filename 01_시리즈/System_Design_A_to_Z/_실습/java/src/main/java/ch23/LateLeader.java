package ch23;

import static lab.Lab.*;

import java.sql.Connection;

/** 정산을 맡은 리더가 잠깐 멈춘 사이 새 리더가 뽑혔어요. 깨어난 옛 리더가 하던 일을 마저 써요. */
public class LateLeader {
    // #region check
    static boolean pay(Connection c, int myTerm, String who) throws Exception {
        int ok = write(c, """
            UPDATE payout SET last_term = ?, paid = paid + 200, by = by || ?
             WHERE day = '12-24' AND last_term < ?""", myTerm, who, myTerm);
        return ok == 1;
    }
    // #endregion
    static boolean payNoCheck(Connection c, int myTerm, String who) throws Exception {
        return write(c, "UPDATE payout SET paid = paid + 200, by = by || ? WHERE day = '12-24'", who) == 1;
    }
    interface Pay { boolean go(Connection c, int term, String who) throws Exception; }
    static void run(String title, Pay pay) throws Exception {
        try (var c = open()) {
            script(c, "DROP TABLE IF EXISTS payout; CREATE TABLE payout(day text PRIMARY KEY, last_term int, paid int, by text); INSERT INTO payout VALUES ('12-24', 6, 0, '')");
            // 리더 가(임기 7)가 확인을 마치고 멈춤 → 리더 나(임기 8)가 지급 → 가가 깨어나 마저 지급
            boolean second = pay.go(c, 8, "나"), first = pay.go(c, 7, "가");
            say("%-18s 나(임기 8) %s, 가(임기 7) %s → 지급 %s점", title, second ? "지급" : "거절", first ? "지급" : "거절", one(c, "SELECT paid FROM payout"));
        }
    }
    public static void main(String[] a) throws Exception { run("임기를 안 보면", LateLeader::payNoCheck); run("임기를 확인하면", LateLeader::pay); }
}
