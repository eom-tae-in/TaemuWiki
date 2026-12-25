package ch02;

import static kit.Kit.*;

import java.util.List;
import java.util.function.Consumer;

/** 보상이 대여의 표를 직접 읽을 때와 알려 준 사실을 받을 때, 대여가 자기 칸 이름을 바꾸면. */
public class SharedTable {
    //#region two
    record Returned(String rental, long atMs) { }                      // 대여가 밖에 약속한 모양

    static final String PEEK =
            "SELECT rental_id, at_ms FROM rental WHERE at_ms IS NOT NULL";

    /** 대여가 스스로 읽어서 약속한 모양으로 건네요. 안쪽 칸 이름은 대여만 알아요. */
    static void tell(java.sql.Connection db, String column, Consumer<Returned> to) {
        String sql = "SELECT rental_id, " + column + " FROM rental"
                + " WHERE " + column + " IS NOT NULL";
        for (var r : rows(db, sql)) {
            var cell = r.split(" \\| ");
            to.accept(new Returned(cell[0], Long.parseLong(cell[1])));
        }
    }
    //#endregion

    public static void main(String[] args) {
        try (var db = h2("ch02")) {
            sql(db, "CREATE TABLE rental(rental_id VARCHAR(32), at_ms BIGINT)", "INSERT INTO rental VALUES('R1', 1774969199999)");
            say("[대여가 칸 이름을 at_ms에서 returned_ms로 바꾸기 전]");
            say("  직접 읽는 보상     %s", attempt(() -> rows(db, PEEK)));
            say("  받아서 쓰는 보상   %s", attempt(() -> told(db, "at_ms")));
            sql(db, "ALTER TABLE rental ALTER COLUMN at_ms RENAME TO returned_ms");
            say("[바꾼 뒤. 두 코드 모두 컴파일은 그대로 돼요]");
            say("  직접 읽는 보상     %s", attempt(() -> rows(db, PEEK)).replaceFirst("\\n[\\s\\S]*", ""));
            say("  받아서 쓰는 보상   %s", attempt(() -> told(db, "returned_ms")));
        } catch (java.sql.SQLException e) { throw new IllegalStateException(e); }
    }

    static List<Returned> told(java.sql.Connection db, String column) { var got = new java.util.ArrayList<Returned>(); tell(db, column, got::add); return got; }
}
