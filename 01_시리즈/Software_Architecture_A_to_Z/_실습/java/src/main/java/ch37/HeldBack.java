package ch37;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.List;

/** 빠진 번호를 기다리고, 너무 오래면 원장에 다시 물어요. 기준 코드 projection.py의 생각을 DB 표로 옮겼어요. */
public class HeldBack {
    record Change(int version, int change, int after) { }
    static Connection db;

    //#region apply
    static void apply(Change c) {
        var old = one(db, "SELECT change FROM held WHERE version = "
                + c.version());
        if (old != null) {                                 // 이미 본 번호
            if (old.equals("" + c.change())) return;
            throw new IllegalStateException("내용 충돌");
        }
        write(db, "INSERT INTO held VALUES(?, ?, ?)",
                c.version(), c.change(), c.after());
        // 확정한 번호의 바로 다음이 있고, 금액도 맞을 때만 앞으로 가요
        while (write(db, """
                MERGE INTO wallet w USING held h
                ON h.version = w.version + 1
                    AND h.after = w.balance + h.change
                WHEN MATCHED THEN UPDATE SET
                    version = h.version, balance = h.after""") == 1) { }
    }
    //#endregion
    static String missing() { return one(db, "SELECT COALESCE(LISTAGG(x, ','), '없음') FROM SYSTEM_RANGE(1, (SELECT COALESCE(MAX(version), 0) FROM held)) r(x) WHERE x NOT IN (SELECT version FROM held) AND x > (SELECT version FROM wallet)"); }
    static void show(int[] w, String what) {
        int waiting = Integer.parseInt(one(db, "SELECT COUNT(*) FROM held WHERE version > (SELECT version FROM wallet)"));
        row(w, what, "%,d점".formatted(Integer.parseInt(one(db, "SELECT balance FROM wallet"))), missing(), waiting + "건", waiting == 0 ? "그대로 보여 줘요" : "새 내역을 확인하고 있어요");
    }
    /** 원장의 주인에게 다시 물어요. */
    static List<Change> ledgerAfter(int version) { return List.of(new Change(1, 200, 1200), new Change(2, 300, 1500), new Change(3, 200, 1700)).stream().filter(c -> c.version() > version).toList(); }

    public static void main(String[] args) {
        db = h2("ch37h"); sql(db, "CREATE TABLE held(version INT PRIMARY KEY, change INT, after INT)", "CREATE TABLE wallet(version INT, balance INT)", "INSERT INTO wallet VALUES(0, 1000)");
        int[] w = {26, 11, 10, 6}; row(w, "일어난 일", "확정 잔액", "빠진 번호", "보류", "화면의 말");
        apply(new Change(2, 300, 1500)); show(w, "2번이 먼저 도착");
        apply(new Change(2, 300, 1500)); show(w, "2번이 한 번 더 도착");
        apply(new Change(1, 200, 1200)); show(w, "1번이 도착");
        sql(db, "DELETE FROM held", "UPDATE wallet SET version = 0, balance = 1000");
        apply(new Change(3, 200, 1700)); show(w, "3번만 오고 1분이 지남");
        ledgerAfter(0).forEach(HeldBack::apply); show(w, "원장에 1번부터 다시 물음");
        say(""); say("같은 번호, 다른 금액: " + attempt(() -> { apply(new Change(1, 900, 1900)); return "조용히 넘어감"; }));
    }
}
