package ch54;

import static kit.Kit.*;

import java.sql.Connection;
import java.time.Instant;

/** 새 보상은 계산만 해서 비교용 표에 적어요. 지급은 하지 않아요. 일부러 정각의 판단을 틀리게 했어요. J05예요. */
public class Shadow {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
    static final Connection DB = h2("shadow54");
    static int right(Instant at) { return at.isBefore(CUT) ? 200 : 300; }
    static int wrong(Instant at) { return at.isAfter(CUT) ? 300 : 200; }

    //#region gate
    /** 넷이 모두 0이어야 넘어가요. */
    static String gate(int missing, int amount, int rider, int policy) {
        return missing + amount + rider + policy == 0 ? "전환해도 돼요" : "보류";
    }
    //#endregion
    static int n(String q) { return Integer.parseInt(one(DB, q)); }
    static void run(String name, java.util.function.ToIntFunction<Instant> neu, int drop) {
        sql(DB, "DROP ALL OBJECTS", "CREATE TABLE ledger(tenant varchar(3), rental varchar(9), rider varchar(9), points int, policy varchar(3), PRIMARY KEY(tenant, rental))", "CREATE TABLE guess(tenant varchar(3), rental varchar(9), rider varchar(9), points int, policy varchar(3), PRIMARY KEY(tenant, rental))");
        for (int i = 0; i < 1000; i++) { int p = right(when(i)); write(DB, "INSERT INTO ledger VALUES(?, ?, ?, ?, ?)", i % 2 == 0 ? "A" : "B", "R" + i, "U" + i % 70, p, p == 200 ? "v1" : "v2"); }
        String before = one(DB, "SELECT count(*) || ', ' || sum(points) FROM ledger");
        for (int i = 0; i < 1000; i++) { int g = neu.applyAsInt(when(i)); if (i != drop) write(DB, "INSERT INTO guess VALUES(?, ?, ?, ?, ?)", i % 2 == 0 ? "A" : "B", "R" + i, "U" + i % 70, g, g == 200 ? "v1" : "v2"); }
        //#region join
        String both = " FROM ledger o JOIN guess g USING (tenant, rental) WHERE ";
        int missing = n("SELECT count(*) FROM ledger o LEFT JOIN guess g"
                + " USING (tenant, rental) WHERE g.points IS NULL");
        int amount = n("SELECT count(*)" + both + "o.points <> g.points");
        int rider = n("SELECT count(*)" + both + "o.rider <> g.rider");
        int policy = n("SELECT count(*)" + both + "o.policy <> g.policy");
        //#endregion
        row(W, name, missing + "건", amount + "건", rider + "건", policy + "건", before.equals(one(DB, "SELECT count(*) || ', ' || sum(points) FROM ledger")) ? "그대로" : "바뀜", gate(missing, amount, rider, policy));
        for (var r : rows(DB, "SELECT o.tenant, o.rental, o.points, g.points FROM ledger o LEFT JOIN guess g USING (tenant, rental) WHERE g.points IS NULL OR o.points <> g.points")) { var c = r.split(" \\| "); say("   %s의 %s: 지금 %s점, 새 계산 %s", c[0], c[1], c[2], c[3].equals("null") ? "없음" : c[3] + "점"); }
        say("   합계만 보면: 지금 %,d점, 새 계산 %,d점", n("SELECT sum(points) FROM ledger"), n("SELECT sum(points) FROM guess"));
    }
    static final int[] W = {22, 8, 8, 9, 8, 10, 14};
    public static void main(String[] args) { row(W, "반납 1,000건", "빠짐", "금액", "이용자", "정책", "원장", "판정"); run("새 계산(정각이 틀림)", Shadow::wrong, 777); run("고친 뒤", Shadow::right, -1); }
    static Instant when(int i) { return CUT.plusSeconds((i - 500) * 60L); }
}
