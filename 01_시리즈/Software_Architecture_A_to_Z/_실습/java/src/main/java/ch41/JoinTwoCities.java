package ch41;

import static kit.Kit.*;

import java.sql.Connection;

/** 따로 돌던 두 지역을 한 표로 합치고, 다시 한 지역만 떼어 내요. 두 지역 모두 R1부터 R1000까지 있어요. */
public class JoinTwoCities {
    static Connection db;
    static String join(String key) {
        sql(db, "DROP TABLE IF EXISTS joined", "CREATE TABLE joined(tenant VARCHAR(9), id VARCHAR(9), rider VARCHAR(9), PRIMARY KEY(" + key + "))"); int ok = 0, no = 0;
        for (String city : new String[]{"A", "B"}) for (int i = 1; i <= 1000; i++) try { write(db, "INSERT INTO joined VALUES(?, ?, ?)", city, "R" + i, "U" + i % 50); ok++; } catch (Sql same) { no++; }
        return "%,d건 들어감, %,d건 부딪힘".formatted(ok, no);
    }
    public static void main(String[] args) {
        db = h2("ch41j"); int[] w = {30}; row(w, "대여의 열쇠", "두 지역을 합치면");
        row(w, "대여 번호만", join("id")); row(w, "지역 + 대여 번호", join("tenant, id"));
        say(""); say("[B 지역만 떼어 내기]");
        //#region split
        sql(db, "CREATE TABLE city_b AS SELECT * FROM joined WHERE tenant = 'B'");
        int gone = write(db, "DELETE FROM joined WHERE tenant = 'B'");
        //#endregion
        say("  옮긴 것 %s건, 지운 것 %,d건, 남은 지역 %s", one(db, "SELECT COUNT(*) FROM city_b"), gone, rows(db, "SELECT DISTINCT tenant FROM joined"));
        say(""); say("[같은 번호 U7은 같은 사람인가요?]");
        say("  A의 U7 대여 %s건, B의 U7 대여 %s건. 번호만으로는 알 수 없어요", one(db, "SELECT COUNT(*) FROM joined WHERE rider = 'U7'"), one(db, "SELECT COUNT(*) FROM city_b WHERE rider = 'U7'"));
    }
}
