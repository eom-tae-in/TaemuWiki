package moduta;

import static moduta.Db.*;

/** 합계는 맞지만 건별로 틀린 것을 이유대로 나누고, 두 번 돌려도 같게 고쳐요. */
class Repair {
    record Line(String ride, int due, int paid, int times, boolean recent) {
        // #region verdict
        /** 숫자만 보고 이유를 나눠요. 방금 반납한 것은 아직 틀린 게 아니에요. */
        String verdict() {
            if (due == paid) return "맞음";
            if (recent) return "기다림";
            if (due == 0) return "근거 없음";            // 사람이 봐요
            if (paid == 0) return "빠짐";
            return paid > due ? "더 줌" : "덜 줌";
        }
        // #endregion
    }
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("audit.sql");
            say("10분 넘게 지난 것만 합계: 줘야 할 것 %d점, 준 것 %d점", sum(db, "SELECT SUM(points) FROM should_pay WHERE returned_at < CURRENT_TIMESTAMP(6) - INTERVAL '10' MINUTE"), sum(db, "SELECT SUM(points) FROM pay_entry"));
            for (var l : lines(db)) say("%s: 줘야 할 것 %d, 준 것 %d, %s", l.ride(), l.due(), l.paid(), l.verdict());
            say("고치기: %d건, 한 번 더 돌리면 %d건", repair(db), repair(db));
            for (var l : lines(db)) say("%s: 줘야 할 것 %d, 준 것 %d, %s", l.ride(), l.due(), l.paid(), l.verdict());
            say("빠졌던 R2의 이벤트가 이제야 오면: %d행", pay(db, "RETURN:R2", "R2", 200, "지급")); say("R4의 이벤트가 오면: %d행", pay(db, "RETURN:R4", "R4", 200, "지급"));
            must(lines(db).stream().allMatch(l -> l.verdict().equals("맞음")), "모두 맞아야 해요");
        });
    }
    static java.util.List<Line> lines(Db db) {
        // #region lines
        return db.jdbc.sql("""
                SELECT s.ride_id, s.points,
                       COALESCE(SUM(p.points), 0), COUNT(p.entry_key),
                       CASE WHEN s.returned_at > CURRENT_TIMESTAMP(6)
                            - INTERVAL '10' MINUTE THEN 1 ELSE 0 END
                FROM should_pay s LEFT JOIN pay_entry p ON p.ride_id = s.ride_id
                GROUP BY s.ride_id, s.points, s.returned_at ORDER BY s.ride_id
                """)
        // #endregion
                .query((r, i) -> new Line(r.getString(1), r.getInt(2), r.getInt(3), r.getInt(4), r.getInt(5) == 1)).list();
    }
    // #region repair
    /** 차이만큼 새 줄을 더해요. 원래 줄은 고치지도 지우지도 않아요. */
    static int repair(Db db) {
        int fixed = 0;
        for (Line l : lines(db)) {
            fixed += switch (l.verdict()) {
                case "빠짐" -> pay(db, "RETURN:" + l.ride(), l.ride(),
                        l.due(), "늦게 지급");           // 원래 지급과 같은 키
                case "더 줌" -> pay(db, "FIX:" + l.ride() + ":" + l.times(),
                        l.ride(), l.due() - l.paid(), "중복 되돌림");
                default -> 0;                            // 기다리거나 사람이 봐요
            };
        }
        return fixed;
    }
    // #endregion
    static int pay(Db db, String key, String ride, int points, String why) {
        try { return db.jdbc.sql("INSERT INTO pay_entry VALUES (?, ?, ?, ?)").params(key, ride, points, why).update(); }
        catch (org.springframework.dao.DuplicateKeyException already) { return 0; }
    }
    static int sum(Db db, String sql) { return db.jdbc.sql(sql).query(Integer.class).single(); }
}
