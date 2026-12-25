package ch39;

import static kit.Kit.*;

import java.sql.Connection;

/** 옛 화면을 켜 둔 채 새 조회 표를 만들고, 대조하고, 읽는 곳만 바꿔요. 원장 20만 줄. PostgreSQL. */
public class SwitchOver {
    static Connection db; static long paid;
    //#region catchUp
    /** 적어 둔 위치 다음부터 만 줄씩. 표와 위치를 함께 커밋해요. */
    static boolean catchUp(String view, String key) throws Exception {
        var from = one(db, "SELECT pos FROM pos WHERE view = ?", view);
        var end = one(db, "SELECT max(id) FROM (SELECT id FROM ledger WHERE id > "
                + from + " ORDER BY id LIMIT 10000) x");
        if (end.equals("null")) return false;
        sql(db, "INSERT INTO " + view + " SELECT " + key
                + ", sum(points), count(*) FROM ledger"
                + " WHERE id > " + from + " AND id <= " + end
                + " GROUP BY 1 ON CONFLICT (wallet) DO UPDATE SET"
                + " points = " + view + ".points + excluded.points,"
                + " n = " + view + ".n + excluded.n",
                "UPDATE pos SET pos = " + end + " WHERE view = '" + view + "'");
        db.commit(); return true;
    }
    //#endregion
    static final String WALLET = "tenant || '·' || rider";
    static void pay(int n) throws Exception { paid += n; sql(db, "INSERT INTO ledger(tenant, rider, points) SELECT CASE WHEN i % 2 = 0 THEN 'A' ELSE 'B' END, 'U' || (i / 2 % 5000), 200 FROM generate_series(1, " + n + ") i"); db.commit(); }
    static String sum(String v, String what) { return one(db, "SELECT " + what + " FROM " + v); }
    static String compare(String v) {
        String lines = sum("view1", "count(*)").equals(sum(v, "count(*)")) ? "같음" : "다름", total = sum("view1", "sum(points)").equals(sum(v, "sum(points)")) ? "같음" : "다름";
        String wrong = one(db, "SELECT count(*) FROM (SELECT * FROM view1 ORDER BY md5(wallet) LIMIT 100) a LEFT JOIN " + v + " b USING (wallet) WHERE a.points IS DISTINCT FROM b.points");
        return "줄 수 " + lines + ", 합계 " + total + ", 표본 100명 중 " + wrong + "명 다름";
    }
    static String reading() { return one(db, "SELECT view FROM reading"); }
    static void show(int[] w, String what, String v) { row(w, what, "%,d".formatted(Long.parseLong(one(db, "SELECT max(id) FROM ledger"))), "%,d".formatted(Long.parseLong(one(db, "SELECT pos FROM pos WHERE view = '" + v + "'"))), reading()); }

    public static void main(String[] args) throws Exception {
        db = pg(); db.setAutoCommit(false);
        sql(db, "DROP TABLE IF EXISTS ledger, view1, view2, view3, pos, reading", "CREATE TABLE ledger(id bigserial PRIMARY KEY, tenant text, rider text, points int)", "CREATE TABLE pos(view text PRIMARY KEY, pos bigint)", "CREATE TABLE reading(view text)", "INSERT INTO reading VALUES('view1')");
        for (String v : new String[]{"view1", "view2", "view3"}) sql(db, "CREATE TABLE " + v + "(wallet text PRIMARY KEY, points bigint, n bigint)", "INSERT INTO pos VALUES('" + v + "', 0)");
        pay(200_000); while (catchUp("view1", WALLET)) { }
        int[] w = {34, 14, 14, 14}; row(w, "단계", "원장의 끝", "새 표의 위치", "읽는 곳");
        show(w, "새 표를 만들기 시작", "view2");
        while (Long.parseLong(one(db, "SELECT pos FROM pos WHERE view = 'view2'")) < 200_000) catchUp("view2", "rider");      // 버그: 지역을 빼먹음
        pay(500); while (catchUp("view1", WALLET)) { } show(w, "20만 줄을 옮김. 새 지급 500건", "view2");
        while (catchUp("view2", "rider")) { } show(w, "나머지를 따라잡음", "view2");
        String bad = compare("view2");
        while (catchUp("view3", WALLET)) { } String good = compare("view3");
        sql(db, "UPDATE reading SET view = 'view3'"); db.commit(); show(w, "고쳐서 다시 만든 표로 바꿈", "view3");
        pay(100); while (catchUp("view1", WALLET)) { } while (catchUp("view3", WALLET)) { }
        sql(db, "UPDATE reading SET view = 'view1'"); db.commit(); show(w, "새 지급 100건 뒤 옛 표로 되돌림", "view1");
        say(""); say("[읽는 곳을 바꾸기 전의 대조]"); say("  지역을 빼먹은 새 표: " + bad); say("  고친 새 표:          " + good);
        long lines = Long.parseLong(one(db, "SELECT count(*) FROM ledger")); say(""); say("원장 %,d줄 = 지급 %,d건 + 다시 만들기가 넣은 %d줄", lines, paid, lines - paid);
        sql(db, "DROP TABLE ledger, view1, view2, view3, pos, reading"); db.commit(); db.close();
    }
}
