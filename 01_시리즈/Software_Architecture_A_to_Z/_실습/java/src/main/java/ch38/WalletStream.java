package ch38;

import static kit.Kit.*;

import java.sql.Connection;

/** 지갑의 이력이 진짜인 판. 두 사람이 같은 때에 500점짜리 쿠폰을 사요. 잔액은 600점이에요. */
public class WalletStream {
    static Connection db; static String unique;

    //#region append
    record Wallet(int version, int balance) { }

    /** 이력을 처음부터 더해 지금을 만들어요. */
    static Wallet load(String id) {
        var r = one(db, "SELECT COALESCE(MAX(version), 0),"
                + " COALESCE(SUM(change), 0)"
                + " FROM event WHERE wallet = ?", id).split(" \\| ");
        return new Wallet(Integer.parseInt(r[0]), Integer.parseInt(r[1]));
    }
    /** 내가 본 것의 바로 다음 번호로만 적을 수 있어요. */
    static void spend(String id, Wallet seen, int points) {
        if (seen.balance() < points)
            throw new IllegalStateException("점수가 모자라요");
        write(db, "INSERT INTO event VALUES(?, ?, ?)",
                id, seen.version() + 1, -points);
    }
    //#endregion

    public static void main(String[] args) {
        int[] w = {22, 9, 22, 24}; row(w, "이력의 약속", "첫 사람", "둘째 사람", "둘째가 다시 읽고", "잔액");
        for (String rule : new String[]{"번호가 겹쳐도 됨", "지갑마다 번호는 하나"}) {
            db = h2("ch38w"); sql(db, "DROP ALL OBJECTS", "CREATE TABLE event(wallet VARCHAR(9), version INT, change INT" + (rule.startsWith("지갑") ? ", PRIMARY KEY(wallet, version)" : "") + ")", "INSERT INTO event VALUES('U1', 1, 1000), ('U1', 2, -400)");
            var first = load("U1"); var second = load("U1");                    // 둘 다 600점을 봤어요
            String a = attempt(() -> { spend("U1", first, 500); return "성공"; });
            String b = attempt(() -> { try { spend("U1", second, 500); return "성공"; } catch (Sql e) { return "실패: 3번이 이미 있음"; } });
            String c = b.equals("성공") ? "-" : attempt(() -> { spend("U1", load("U1"), 500); return "성공"; }).replace("IllegalStateException: ", "");
            row(w, rule, a, b, c, load("U1").balance() + "점");
        }
    }
}
