package ch50;

import static kit.Kit.*;

import java.util.Set;

/** 요청에 적힌 지역, 로그인한 사람의 지역, 대여의 지역. 셋을 어디까지 견주는지에 따라 무엇이 새는지 봐요. */
public class WhoAreYou {
    //#region login
    /** 로그인할 때 정해져요. 요청이 바꿀 수 없어요. */
    record Login(String name, Set<String> regions, boolean canSeeRider) { }
    /** 이용자가 마음대로 적을 수 있어요. */
    record Request(String region, String rentalId) { }
    //#endregion
    static final java.sql.Connection DB = h2("who50");
    static String find(String region, String id) { return one(DB, "SELECT rider FROM rental WHERE tenant = ? AND id = ?", region, id); }

    static String trustRequest(Login who, Request q) { return find(q.region(), q.rentalId()); }
    //#region check
    static String checked(Login who, Request q) {
        if (!who.regions().contains(q.region())) return "거절 403";
        String rider = find(q.region(), q.rentalId());
        if (rider == null) return "없음 404";
        return who.canSeeRider() ? rider : rider.charAt(0) + "**";
    }
    //#endregion
    public static void main(String[] args) {
        sql(DB, "CREATE TABLE rental(tenant varchar(5), id varchar(5), rider varchar(9), PRIMARY KEY(tenant, id))", "INSERT INTO rental VALUES('A','R1','U1'),('B','R1','U7'),('B','R2','U8')");
        var a = new Login("A 담당자", Set.of("A"), true); var guest = new Login("A 상담원", Set.of("A"), false); var head = new Login("본사", Set.of("A", "B"), true); int[] w = {12, 26, 22};
        row(w, "로그인", "요청", "요청의 지역만 믿으면", "로그인과 견주면");
        for (var c : new Object[][]{{a, new Request("A", "R1")}, {a, new Request("B", "R1")}, {a, new Request("A", "R2")}, {guest, new Request("A", "R1")}, {head, new Request("B", "R1")}}) { var l = (Login) c[0]; var q = (Request) c[1]; row(w, l.name(), "지역 " + q.region() + "의 " + q.rentalId(), java.util.Objects.requireNonNullElse(trustRequest(l, q), "없음 404"), checked(l, q)); }
    }
}
