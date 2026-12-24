package moduta;

import java.util.*;

/** 하루의 기록이 서로 맞는지 건별로 봐요. 합계만 보면 서로 가려지는 것이 있어요. */
class Audit {
    // #region audit
    static final Map<String, String> CHECKS = new LinkedHashMap<>();
    static {
        CHECKS.put("반납했는데 보낼 소식이 없음", """
                SELECT r.rental_id FROM rental r
                LEFT JOIN outbox o ON o.ride_id = r.rental_id
                WHERE r.returned_at IS NOT NULL AND o.event_id IS NULL""");
        CHECKS.put("소식이 아직 안 나감", """
                SELECT ride_id FROM outbox WHERE sent_at IS NULL""");
        CHECKS.put("반납했는데 보상이 없음", """
                SELECT r.rental_id FROM rental r
                LEFT JOIN reward_grant g ON g.ride_id = r.rental_id
                WHERE r.returned_at IS NOT NULL AND g.ride_id IS NULL""");
        CHECKS.put("보상의 근거가 없음", """
                SELECT g.ride_id FROM reward_grant g
                LEFT JOIN rental r ON r.rental_id = g.ride_id
                WHERE r.returned_at IS NULL""");
    }
    // #endregion

    /** 문제가 있는 것만 돌려줘요. 비어 있으면 모두 맞아요. */
    static Map<String, List<String>> problems(Db db) {
        var found = new LinkedHashMap<String, List<String>>();
        CHECKS.forEach((name, sql) -> { var bad = db.jdbc.sql(sql).query(String.class).list(); if (!bad.isEmpty()) found.put(name, bad); });
        int wallet = db.jdbc.sql("SELECT balance FROM wallet WHERE rider_id = 'U1'").query(Integer.class).single(), grants = db.jdbc.sql("SELECT COALESCE(SUM(points), 0) FROM reward_grant").query(Integer.class).single();
        if (wallet != 1000 + grants) found.put("지갑이 지급의 합과 다름", List.of(wallet + "점"));
        var fee = new ArrayList<String>(); var c = new Charger(db);
        db.jdbc.sql("SELECT rental_id FROM rental WHERE returned_at IS NOT NULL ORDER BY rental_id").query(String.class).list().forEach(id -> { if (c.net(id) != shouldPay(db, id)) fee.add(id + " " + c.net(id) + "원"); });
        if (!fee.isEmpty()) found.put("요금이 규칙과 다름", fee);
        return found;
    }
    // #region fee
    /** 시작과 반납 시각만으로 다시 계산해요. 원장은 보지 않아요. */
    static int shouldPay(Db db, String id) {
        var r = new Charger(db).lockRental(id);
        int blocks = FeeKt.blocks(
                FeeKt.RULE_1, r.started(), r.returned(), r.returned());
        return 200 * blocks;
    }
    // #endregion
}
