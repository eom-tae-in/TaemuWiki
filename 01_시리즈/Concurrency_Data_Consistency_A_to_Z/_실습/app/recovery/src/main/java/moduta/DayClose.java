package moduta;

import static moduta.Db.*;

/** 5월 18일을 자정 5분 뒤에 마감했어요. 23시 58분에 반납한 소식은 0시 20분에 왔어요. */
class DayClose {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("audit.sql");
            // #region close
            db.jdbc.sql("""
                    INSERT INTO day_close
                    SELECT DATE '2026-05-18', TIMESTAMP '2026-05-19 00:05:00',
                           COUNT(*), SUM(points)
                    FROM ride_return
                    WHERE returned_at >= '2026-05-18' AND returned_at < '2026-05-19'
                      AND received_at <= '2026-05-19 00:05:00'
                    """).update();
            // #endregion
            say("5월 19일 0시 5분에 마감: %s", closed(db));
            say("다음 날 아침에 다시 세면: %s", db.jdbc.sql("SELECT COUNT(*), SUM(points) FROM ride_return WHERE returned_at >= '2026-05-18' AND returned_at < '2026-05-19'").query((r, i) -> r.getInt(1) + "건 " + r.getInt(2) + "점").single());
            say("받은 날로 세면: 18일 %d건, 19일 %d건", db.count("ride_return WHERE received_at < '2026-05-19'"), db.count("ride_return WHERE received_at >= '2026-05-19'"));
            say("마감 뒤에 알게 된 것을 적음: %d건, 한 번 더 돌리면 %d건", late(db), late(db));
            say("마감 %s + 보정 %d점", closed(db), db.jdbc.sql("SELECT SUM(points) FROM day_change").query(Integer.class).single()); must(db.count("day_change") == 1, "한 번");
        });
    }
    static String closed(Db db) { return db.jdbc.sql("SELECT rides, points FROM day_close").query((r, i) -> r.getInt(1) + "건 " + r.getInt(2) + "점").single(); }
    static int late(Db db) {
        // #region late
        return db.jdbc.sql("""
                INSERT INTO day_change
                SELECT c.day_of, r.ride_id, r.points, '늦게 도착'
                FROM ride_return r
                JOIN day_close c ON c.day_of = CAST(r.returned_at AS DATE)
                WHERE r.received_at > c.as_of
                  AND NOT EXISTS (SELECT 1 FROM day_change x
                      WHERE x.day_of = c.day_of AND x.ride_id = r.ride_id)
                """).update();
        // #endregion
    }
}
