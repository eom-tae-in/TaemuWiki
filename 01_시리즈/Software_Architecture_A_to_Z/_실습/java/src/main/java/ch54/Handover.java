package ch54;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

/** 지급할 권한을 옛 보상에서 새 보상으로 넘기고, 다시 되돌려요. DB 두 개를 흉내 낸 스키마 둘이에요. J06이에요. */
public class Handover {
    static Connection db;
    //#region pay
    /** 내 DB에 "지금은 내 차례"라고 적혀 있을 때만 지급해요. */
    static int pay(String side, String tenant, String rental, int epoch) {
        return write(db, """
                INSERT INTO %1$s.ledger
                SELECT ?, ?, 200, ? FROM %1$s.turn
                WHERE tenant = ? AND mine AND epoch = ? FOR SHARE
                ON CONFLICT DO NOTHING""".formatted(side),
                tenant, rental, side, tenant, epoch);
    }
    //#endregion
    static void fresh() { for (var s : new String[]{"s54_old", "s54_new"}) sql(db, "DROP SCHEMA IF EXISTS " + s + " CASCADE", "CREATE SCHEMA " + s, "CREATE TABLE " + s + ".turn(tenant text PRIMARY KEY, mine boolean, epoch int)", "CREATE TABLE " + s + ".ledger(tenant text, rental text, points int, origin text, PRIMARY KEY(tenant, rental))"); sql(db, "INSERT INTO s54_old.turn VALUES('A', true, 1), ('B', true, 1)", "INSERT INTO s54_new.turn VALUES('A', false, 1), ('B', false, 1)"); }
    //#region steps
    static void stop(String side) {
        write(db, "UPDATE " + side + ".turn SET mine = false WHERE tenant = 'A'");
    }
    /** 이미 준 것을 넘겨요. 돈이 아니라 "줬다"는 기록이에요. */
    static void handRecords(String from, String to) {
        write(db, "INSERT INTO " + to + ".ledger SELECT * FROM " + from
                + ".ledger WHERE tenant = 'A' ON CONFLICT DO NOTHING");
    }
    static void start(String side, int epoch) {
        write(db, "UPDATE " + side + ".turn SET mine = true, epoch = ?"
                + " WHERE tenant = 'A'", epoch);
    }
    //#endregion
    static final int[] W = {36, 9, 9, 7, 7, 7, 4};
    static int n(String q) { return Integer.parseInt(one(db, q)); }
    /** 저마다 실제로 준 것만 세요(origin이 자기 이름). 넘겨받은 기록은 돈이 아니에요. */
    static void show(String when, int expected) {
        String all = "(SELECT tenant, rental FROM s54_old.ledger WHERE origin = 's54_old' UNION ALL SELECT tenant, rental FROM s54_new.ledger WHERE origin = 's54_new') p WHERE tenant = 'A'";
        int paid = n("SELECT count(*) FROM " + all), kinds = n("SELECT count(DISTINCT rental) FROM " + all);
        row(W, when, one(db, "SELECT mine FROM s54_old.turn WHERE tenant = 'A'").startsWith("t") ? "씀" : "-", one(db, "SELECT mine FROM s54_new.turn WHERE tenant = 'A'").startsWith("t") ? "씀" : "-", paid + "건", (expected - kinds) + "건", (paid - kinds) + "건", n("SELECT count(*) FROM s54_old.ledger WHERE tenant = 'B'") + "건");
    }
    static final List<String> TODO = new ArrayList<>();
    /** 반납 하나가 와서, 두 쪽이 저마다 자기가 아는 번호로 지급을 해 봐요. 아무도 못 하면 줄에 남아요. */
    static void arrive(String rental, int oldEpoch, int newEpoch) { TODO.add(rental); drain(oldEpoch, newEpoch); }
    static void drain(int oldEpoch, int newEpoch) { TODO.removeIf(r -> pay("s54_old", "A", r, oldEpoch) + pay("s54_new", "A", r, newEpoch) > 0); }

    public static void main(String[] args) throws Exception {
        try (var c = pg()) {
            db = c; fresh(); row(W, "때(A 지역)", "옛 보상", "새 보상", "지급", "빠짐", "두 번", "B"); pay("s54_old", "B", "R1", 1);
            arrive("R1", 1, 2); arrive("R2", 1, 2); show("옛 보상이 지급함", 2);
            stop("s54_old"); arrive("R3", 1, 2); show("옛 보상을 멈춤(R3이 기다림)", 3);
            handRecords("s54_old", "s54_new"); start("s54_new", 2); drain(1, 2); show("기록을 넘기고 새 보상을 켬", 3);
            pay("s54_new", "A", "R1", 2); show("R1의 소식이 다시 옴", 3); pay("s54_old", "A", "R3", 1); show("늦게 깬 옛 작업자가 또 하려 함", 3);
            arrive("R4", 1, 2); show("새 보상이 R4를 지급함", 4);
            stop("s54_new"); handRecords("s54_new", "s54_old"); start("s54_old", 3); pay("s54_old", "A", "R4", 3); show("복귀: 옛 보상으로, R4가 다시 옴", 4); arrive("R5", 3, 2); show("옛 보상이 R5를 지급함", 5);
            say("\n[차례를 바꾸면]"); fresh(); TODO.clear(); pay("s54_old", "A", "R1", 1); start("s54_new", 2); handRecords("s54_old", "s54_new"); pay("s54_old", "A", "R2", 1); pay("s54_new", "A", "R2", 2); stop("s54_old"); show("새 보상을 먼저 켜고 옛것을 멈춤", 2);
            fresh(); pay("s54_old", "A", "R1", 1); stop("s54_old"); start("s54_new", 2); pay("s54_new", "A", "R1", 2); show("기록을 안 넘기고 켬(R1이 다시 옴)", 1);
            sql(db, "DROP SCHEMA s54_old CASCADE", "DROP SCHEMA s54_new CASCADE");
        }
    }
}
