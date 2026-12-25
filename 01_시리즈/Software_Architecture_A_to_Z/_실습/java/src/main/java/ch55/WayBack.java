package ch55;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.List;

/** 칸 하나를 바꾸는 이관을 단계마다 멈추고, 옛 코드를 다시 올리면 무엇을 잃는지 세요. */
public class WayBack {
    static Connection db; static int id;
    //#region steps
    record Step(String name, String schema, boolean writeOld, boolean writeNew) { }
    static final List<Step> PLAN = List.of(
            new Step("새 칸을 더함",
                    "ALTER TABLE pay ADD points int", true, false),
            new Step("두 칸에 함께 씀", null, true, true),
            new Step("옛 줄을 채우고, 새 칸으로 읽음",
                    "UPDATE pay SET points = won / 10", true, true),
            new Step("옛 칸에는 안 씀", null, false, true),
            new Step("옛 칸을 지움", "ALTER TABLE pay DROP COLUMN won",
                    false, true));
    //#endregion
    /** 단계마다 열 건씩 새로 지급해요. */
    static void traffic(Step s) { for (int i = 0; i < 10; i++) { id++; if (s.writeOld() && s.writeNew()) write(db, "INSERT INTO pay(id, won, points) VALUES(?, 3000, 300)", id); else if (s.writeOld()) write(db, "INSERT INTO pay(id, won) VALUES(?, 3000)", id); else write(db, "INSERT INTO pay(id, points) VALUES(?, 300)", id); } }
    /** 옛 코드는 won 칸만 알아요. */
    static String oldCodeSees() { try { return one(db, "SELECT count(*) FROM pay WHERE won IS NOT NULL") + "건"; } catch (Sql e) { return "켜지지 않음"; } }

    public static void main(String[] args) {
        db = h2("wayback"); sql(db, "CREATE TABLE pay(id int PRIMARY KEY, won int)"); for (int i = 0; i < 10; i++) write(db, "INSERT INTO pay VALUES(?, 2000)", ++id);
        int[] w = {32, 11, 19, 16}; row(w, "단계", "지금까지", "옛 코드가 보는 것", "옛 코드로 돌아가면");
        for (var s : PLAN) { if (s.schema() != null) sql(db, s.schema()); traffic(s); String sees = oldCodeSees(); row(w, s.name(), id + "건", sees, sees.equals(id + "건") ? "잃는 것 없음" : sees.startsWith("켜") ? "못 돌아감" : (id - Integer.parseInt(sees.replace("건", ""))) + "건이 안 보임"); }
    }
}
