package ch54;

import static kit.Kit.*;

import java.sql.Connection;

/** "두 곳에 쓴다"의 두 뜻. 같은 기록을 두 곳에 적는 것과, 두 곳이 저마다 지급하는 것. */
public class BothWrite {
    static final Connection OLD = h2("bw_old"), NEW = h2("bw_new");
    static void fresh() { for (var db : new Connection[]{OLD, NEW}) sql(db, "DROP ALL OBJECTS", "CREATE TABLE ledger(rental varchar(9) PRIMARY KEY, points int)", "CREATE TABLE copy(rental varchar(9) PRIMARY KEY, points int)", "CREATE TABLE todo(rental varchar(9) PRIMARY KEY, points int)"); }
    static int sum(Connection db, String t) { return Integer.parseInt(one(db, "SELECT coalesce(sum(points), 0) FROM " + t)); }
    static final int[] W = {36, 14, 14, 18};
    static void show(String name, int paid, String copy) { row(W, name, "%,d점".formatted(paid), copy, paid == 1000 && copy.equals("1,000점") ? "맞음" : "틀림"); }

    public static void main(String[] args) {
        row(W, "반납 다섯 건, 200점씩", "지급한 돈", "새 쪽의 기록", "맞나요"); fresh();
        // 앱이 두 DB에 차례로 써요. 넷째에서 둘째 쓰기가 실패해요
        for (int i = 1; i <= 5; i++) { write(OLD, "INSERT INTO ledger VALUES(?, 200)", "R" + i); if (i != 4) write(NEW, "INSERT INTO copy VALUES(?, 200)", "R" + i); } show("앱이 두 곳에 기록", sum(OLD, "ledger"), "%,d점".formatted(sum(NEW, "copy")));
        fresh(); for (int i = 1; i <= 5; i++) { write(OLD, "INSERT INTO ledger VALUES(?, 200)", "R" + i); write(NEW, "INSERT INTO ledger VALUES(?, 200)", "R" + i); } show("두 곳이 저마다 지급", sum(OLD, "ledger") + sum(NEW, "ledger"), "%,d점".formatted(sum(NEW, "ledger")));
        fresh();
        for (int i = 1; i <= 5; i++) {
            String id = "R" + i;
            try {
                OLD.setAutoCommit(false);
                //#region one
                write(OLD, "INSERT INTO ledger VALUES(?, 200)", id);   // 지급은 여기만
                write(OLD, "INSERT INTO todo VALUES(?, 200)", id);     // 알릴 일
                OLD.commit();                                          // 함께 커밋
                //#endregion
                OLD.setAutoCommit(true);
            } catch (java.sql.SQLException e) { throw new IllegalStateException(e); }
            if (i != 4) carry();                                       // 넷째의 전달은 실패했다가
        }
        show("한 곳이 지급하고 알림을 남김", sum(OLD, "ledger"), "%,d점".formatted(sum(NEW, "copy")));
    }
    /** 남은 것을 모두 날라요. 다시 해도 한 번만 들어가요. */
    static void carry() { for (var id : rows(OLD, "SELECT rental FROM todo")) { write(NEW, "MERGE INTO copy KEY(rental) VALUES(?, 200)", id); write(OLD, "DELETE FROM todo WHERE rental = ?", id); } }
}
