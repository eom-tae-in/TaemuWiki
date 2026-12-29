package ch09;

import static lab.Lab.*;

import java.sql.Connection;

/** 요청 키를 24시간 뒤에 지우는 서비스에, 이틀 꺼져 있던 전화기가 옛 키를 다시 보내요. */
public class KeyExpiry {
    // #region topup
    static String topUp(Connection c, String key, int day) throws Exception {
        write(c, "DELETE FROM keys WHERE day < ?", day - 1);                       // 하루 지난 키를 지워요
        if (write(c, "INSERT INTO keys VALUES (?, ?) ON CONFLICT DO NOTHING", key, day) == 0) return "이미 처리함";
        int paid = write(c, "INSERT INTO ledger(order_no, won) VALUES (?, 10000) ON CONFLICT DO NOTHING", key);
        return paid == 1 ? "충전함" : "원장에 이미 있음";
    }
    // #endregion
    public static void main(String[] x) throws Exception {
        for (String unique : new String[]{"", " UNIQUE"}) {
            say(unique.isEmpty() ? "[키 표만 믿을 때]" : "[원장에도 고유 조건이 있을 때]");
            try (var c = open()) {
                script(c, "DROP TABLE IF EXISTS keys, ledger; CREATE TABLE keys(k text PRIMARY KEY, day int); CREATE TABLE ledger(order_no text" + unique + ", won int)");
                say("  1일  P1  %s", topUp(c, "P1", 1));
                say("  1일  P1  %s", topUp(c, "P1", 1));
                say("  3일  P1  %s", topUp(c, "P1", 3));
                say("  원장 합계 %,d원", (Long) one(c, "SELECT sum(won) FROM ledger"));
            }
        }
    }
}
