package ch54;

import static kit.Kit.*;

import java.sql.Connection;

/** 이미 준 포인트가 틀렸을 때. 줄을 고치지 않고 정정 줄을 더해요. */
public class Correct {
    static final Connection DB = h2("correct54");
    //#region correct
    /** 누가, 왜, 어느 지급을 고치는지 없으면 넣을 수 없어요. */
    static int correct(String request, String rental, int diff,
                       String why, String by) {
        return write(DB, """
                INSERT INTO ledger
                    (tenant, rental, purpose, ref, points, why, by_whom)
                SELECT tenant, rental, 'CORRECTION', ?, ?, ?, ? FROM ledger o
                WHERE rental = ? AND purpose = 'RETURN' AND NOT EXISTS
                    (SELECT 1 FROM ledger x WHERE x.ref = ?)""",
                request, diff, why, by, rental, request);
    }
    //#endregion
    public static void main(String[] args) {
        sql(DB, "CREATE TABLE ledger(tenant varchar(3), rental varchar(9), purpose varchar(12), ref varchar(9), points int, why varchar(40) NOT NULL, by_whom varchar(20) NOT NULL, PRIMARY KEY(tenant, rental, purpose, ref))", "INSERT INTO ledger VALUES('A', 'R7', 'RETURN', '-', 200, '반납', '시스템')");
        int[] w = {36, 10, 12}; row(w, "한 일", "더한 줄", "R7의 합계"); Runnable sum = () -> { };
        for (var c : new Object[][]{{"처음 지급(200점, 300점이 맞음)", null, null}, {"C-31로 100점 정정", "R7", "C-31"}, {"C-31을 또 누름", "R7", "C-31"}, {"없는 지급 R9를 정정", "R9", "C-32"}}) { int added = c[1] == null ? 1 : correct((String) c[2], (String) c[1], 100, "정각 판단 오류", "담당자 김"); row(w, c[0], added + "줄", one(DB, "SELECT sum(points) FROM ledger WHERE rental = 'R7'") + "점"); }
        say("\n남은 기록"); int[] v = {12, 7, 8, 16, 12}; for (var l : rows(DB, "SELECT purpose, ref, points, why, by_whom FROM ledger ORDER BY purpose DESC")) row(v, (Object[]) l.split(" \\| "));
    }
}
