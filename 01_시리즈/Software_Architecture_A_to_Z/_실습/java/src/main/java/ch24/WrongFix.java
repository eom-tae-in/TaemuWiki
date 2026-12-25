package ch24;

import static kit.Kit.*;

import java.time.*;

/** 보상 담당자가 300점을 주려고 대여의 반납 시각을 고친 날과, 원장에 정정을 더한 날을 견줘요. */
public class WrongFix {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    static java.sql.Connection fresh(String name) {
        var db = h2(name);
        sql(db, "CREATE TABLE rental(id VARCHAR(9), started_at TIMESTAMP WITH TIME ZONE, closed_at TIMESTAMP WITH TIME ZONE)", "INSERT INTO rental VALUES('R1', '2026-03-31 14:30:00+00', '2026-03-31 14:59:59.999+00')",
                "CREATE TABLE ledger(no INT AUTO_INCREMENT, rental_id VARCHAR(9), reason VARCHAR(40), points INT)", "INSERT INTO ledger(rental_id, reason, points) VALUES('R1', '반납 v1', 200)");
        return db;
    }
    /** 요금은 대여의 시각으로 계산해요. 30분까지 무료, 그 뒤 10분마다 100원. */
    static long fee(java.sql.Connection db) {
        long ms = Long.parseLong(one(db, "SELECT CAST(EXTRACT(EPOCH FROM closed_at - started_at) * 1000 AS BIGINT) FROM rental"));
        return ms <= 1_800_000 ? 0 : (ms - 1_800_000 + 599_999) / 600_000 * 100;
    }
    static void show(String title, java.sql.Connection db) {
        say("[%s]", title);
        say("  받을 점수 %s점, 요금 %d원", one(db, "SELECT SUM(points) FROM ledger"), fee(db));
        for (var r : rows(db, "SELECT no, reason, points FROM ledger ORDER BY no")) say("  원장 %s", r);
    }
    public static void main(String[] args) throws Exception {
        try (var a = fresh("wrong"); var b = fresh("right")) {
            show("민원 전", a);
            //#region wrong
            // 보상 담당자가 대여의 시각을 1초 뒤로 옮기고 다시 계산했어요
            write(a, "UPDATE rental SET closed_at = closed_at + INTERVAL '1' SECOND");
            write(a, "UPDATE ledger SET points = 300 WHERE rental_id = 'R1'");
            //#endregion
            show("대여의 표를 고쳐서 맞춤", a);
            //#region right
            // 보상이 자기 원장에 까닭과 함께 한 줄을 더해요
            write(b, "INSERT INTO ledger(rental_id, reason, points)"
                    + " VALUES('R1', '정정: 민원 0412', 100)");
            //#endregion
            show("자기 원장에 정정을 더함", b);
        }
    }
}
