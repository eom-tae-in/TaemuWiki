package moduta;

import static moduta.Db.*;

/** 오류는 하나도 없는데 일이 안 끝나고 있어요. 가장 오래 기다린 것의 나이를 물어요. */
class OldestWaiting {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("event.sql"); db.run("order.sql"); db.run("device.sql");
            for (var v : new int[][]{{8, 40}, {9, 26}, {10, 1}}) db.jdbc.sql("INSERT INTO outbox (event_id, tenant_id, ride_id, version_no, body, created_at, sent_at) VALUES (?, 'A', 'R1', ?, '-', CURRENT_TIMESTAMP(6) - INTERVAL '" + v[1] + "' MINUTE, " + (v[0] == 8 ? "CURRENT_TIMESTAMP(6)" : "NULL") + ")").params("E" + v[0], v[0]).update();
            db.jdbc.sql("INSERT INTO unlock_job VALUES ('A', 'AP1', 'C1', 'B17', 8, 'SENT', 1, '보냄', CURRENT_TIMESTAMP(6) - INTERVAL '3' MINUTE)").update();
            // #region oldest
            var rows = db.jdbc.sql("""
                    SELECT '안 보낸 소식' AS what, COUNT(*) AS n,
                           MIN(created_at) AS since FROM outbox WHERE sent_at IS NULL
                    UNION ALL
                    SELECT '결과 모르는 명령', COUNT(*), MIN(next_check_at)
                    FROM unlock_job WHERE job_state = 'SENT'
                    UNION ALL
                    SELECT '빈 번호를 기다림', COUNT(*), MIN(arrived_at)
                    FROM wallet_change WHERE applied = 0
                    """)
            // #endregion
                    .query((r, i) -> { var t = r.getTimestamp(3); return r.getString(1) + ": " + r.getInt(2) + "건" + (t == null ? "" : ", 가장 오래된 것 " + age(db, r.getString(1)) + "분 전부터"); }).list();
            rows.forEach(s -> say("%s", s));
        });
    }
    static int age(Db db, String what) {
        String sql = what.startsWith("안") ? "SELECT CURRENT_TIMESTAMP(6), MIN(created_at) FROM outbox WHERE sent_at IS NULL" : "SELECT CURRENT_TIMESTAMP(6), MIN(next_check_at) FROM unlock_job WHERE job_state = 'SENT'";
        return db.jdbc.sql(sql).query((r, i) -> (int) ((r.getTimestamp(1).getTime() - r.getTimestamp(2).getTime()) / 60000)).single();
    }
}
