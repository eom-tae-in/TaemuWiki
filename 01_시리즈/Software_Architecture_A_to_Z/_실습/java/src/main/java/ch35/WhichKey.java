package ch35;

import static kit.Kit.*;

import java.sql.Connection;

/** "한 번만"을 거는 자리를 바꿔 가며 같은 네 번의 도착을 받아요. */
public class WhichKey {
    record In(String tenant, String event, String rental, int points) { }
    //#region keys
    static final String[][] KEYS = {
            {"아무 데도 안 걸음", null, null},
            {"사건 번호만", "tenant, event_id", null},
            {"업무 키만", null, "tenant, rental_id, purpose"},
            {"지역 없는 업무 키", null, "rental_id, purpose"},
            {"둘 다", "tenant, event_id", "tenant, rental_id, purpose"}};
    //#endregion
    static int post(Connection db, In e) {
        try {
            sql(db, "INSERT INTO inbox VALUES('%s', '%s')".formatted(e.tenant(), e.event()));
            sql(db, "INSERT INTO ledger VALUES('%s', '%s', 'RETURN', %d)".formatted(e.tenant(), e.rental(), e.points())); return e.points();
        } catch (Sql duplicate) { return 0; }
    }
    public static void main(String[] args) {
        var in = new In[]{new In("A", "E1", "R1", 200), new In("A", "E1", "R1", 200), new In("A", "E2", "R1", 200), new In("B", "E1", "R1", 300)};
        int[] w = {19, 8, 14, 15, 9, 14}; row(w, "거는 자리", "A의 E1", "E1을 한 번 더", "E2로 같은 반납", "B의 E1", "A / B 잔액");
        for (var k : KEYS) {
            var db = h2("ch35k"); sql(db, "DROP ALL OBJECTS", "CREATE TABLE inbox(tenant VARCHAR(9), event_id VARCHAR(9)" + (k[1] == null ? "" : ", PRIMARY KEY(" + k[1] + ")") + ")", "CREATE TABLE ledger(tenant VARCHAR(9), rental_id VARCHAR(9), purpose VARCHAR(9), points INT" + (k[2] == null ? "" : ", UNIQUE(" + k[2] + ")") + ")");
            var c = new String[4]; for (int i = 0; i < 4; i++) c[i] = "+" + post(db, in[i]); int[] want = {200, 0, 0, 300}; for (int i = 0; i < 4; i++) if (!c[i].equals("+" + want[i])) c[i] += " 틀림";
            row(w, k[0], c[0], c[1], c[2], c[3], "%,d / %,d".formatted(1000 + Integer.parseInt(one(db, "SELECT COALESCE(SUM(points),0) FROM ledger WHERE tenant='A'")), 1000 + Integer.parseInt(one(db, "SELECT COALESCE(SUM(points),0) FROM ledger WHERE tenant='B'"))));
        }
    }
}
