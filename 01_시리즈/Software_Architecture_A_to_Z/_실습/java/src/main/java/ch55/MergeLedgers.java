package ch55;

import static kit.Kit.*;

import java.sql.Connection;

/** 나뉘어 있던 원장 둘을 하나로 합쳐요. 저마다 1번부터 번호를 매겼고, 한 건은 양쪽에 다 있어요. */
public class MergeLedgers {
    static final Connection DB = h2("merge55");
    static void fresh() { sql(DB, "DROP ALL OBJECTS", "CREATE TABLE a(no int PRIMARY KEY, rental varchar(9), points int, paid boolean)", "CREATE TABLE b(no int PRIMARY KEY, rental varchar(9), points int, paid boolean)", "INSERT INTO a VALUES(1, 'R1', 200, true), (2, 'R2', 200, true), (3, 'R3', 300, true)", "INSERT INTO b VALUES(1, 'R3', 300, false), (2, 'R4', 300, true), (3, 'R5', 300, true)", "CREATE TABLE one(no int GENERATED ALWAYS AS IDENTITY, rental varchar(9), points int, origin varchar(3), origin_no int, UNIQUE(rental))", "CREATE TABLE by_no(no int PRIMARY KEY, rental varchar(9), points int)"); }
    public static void main(String[] args) {
        fresh(); int[] w = {34, 10, 12, 24}; row(w, "방법", "줄", "합계", "빠진 반납");
        row(w, "합치기 전(실제로 준 것)", one(DB, "SELECT count(*) FROM (SELECT * FROM a WHERE paid UNION ALL SELECT * FROM b WHERE paid)") + "줄", "%,d점".formatted(Integer.parseInt(one(DB, "SELECT sum(points) FROM (SELECT * FROM a WHERE paid UNION ALL SELECT * FROM b WHERE paid)"))), "-");
        sql(DB, "INSERT INTO by_no SELECT no, rental, points FROM a", "MERGE INTO by_no KEY(no) SELECT no, rental, points FROM b"); show(w, "원장 번호로 맞춰 합침", "by_no");
        //#region merge
        for (String from : new String[]{"a", "b"})
            sql(DB, """
                    INSERT INTO one(rental, points, origin, origin_no)
                    SELECT rental, points, '%1$s', no FROM %1$s
                    WHERE paid ORDER BY no""".formatted(from));
        //#endregion
        show(w, "반납 번호로 합치고 출신을 남김", "one"); say("\n옛 번호로도 찾을 수 있어요"); for (var r : rows(DB, "SELECT no, rental, origin, origin_no FROM one ORDER BY no")) { var c = r.split(" \\| "); row(new int[]{14, 8, 24}, "새 번호 " + c[0], c[1], "옛 원장 " + c[2].toUpperCase() + "의 " + c[3] + "번"); }
    }
    static void show(int[] w, String name, String t) { var gone = rows(DB, "SELECT rental FROM (SELECT rental FROM a UNION SELECT rental FROM b) x WHERE rental NOT IN (SELECT rental FROM " + t + ") ORDER BY 1"); row(w, name, one(DB, "SELECT count(*) FROM " + t) + "줄", "%,d점".formatted(Integer.parseInt(one(DB, "SELECT sum(points) FROM " + t))), gone.isEmpty() ? "없음" : String.join(", ", gone)); }
}
