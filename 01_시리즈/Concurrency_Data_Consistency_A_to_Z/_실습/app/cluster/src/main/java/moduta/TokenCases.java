package moduta;

import static moduta.Db.*;

/** T15의 변형 넷: 번호가 있어도 어디까지 지켜 줄까요? */
class TokenCases {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            var x = new Leases(db);
            db.run("job.sql"); long a = x.take("A", 60).orElseThrow(); expire(db); long b = x.take("B", 60).orElseThrow();
            say("늦은 A가 확인 없이 놓으면: %d행 지움, C도 %s번을 받음 (B는 아직 일하는 중)", x.freeAnyone(), x.take("C", 60).map(String::valueOf).orElse("못 받음"));
            db.run("job.sql"); a = x.take("A", 60).orElseThrow(); expire(db); b = x.take("B", 60).orElseThrow();
            say("늦은 A가 자기 번호로 놓으면: %d행, C는 %s", x.free("A", a), x.take("C", 60).map(String::valueOf).orElse("못 받음"));
            say("B가 받기만 하고 아직 안 썼으면: A의 %d번 저장 %d행, 그다음 B의 %d번 저장 %d행", a, x.save(a, "A의 값"), b, x.save(b, "B의 값"));
            db.jdbc.sql("UPDATE job_lease SET fence_no = 40, expires_at = '2026-01-01 00:00:00'").update();                 // 옛 백업으로 되돌린 임대 표
            long c = x.take("C", 60).orElseThrow();
            say("임대 표가 옛 값으로 되돌아가면: 새 작업자 C가 %d번을 받음, 저장 %d행", c, x.save(c, "C의 값"));
            say("발급자가 둘이라 43번이 두 장이면: D 저장 %d행, E 저장 %d행", x.save(43, "D의 값"), x.save(43, "E의 값"));
            say("한 번호로 두 번 쓰면: 첫 번째 %d행, 두 번째 %d행", x.save(44, "중간"), x.save(44, "끝"));
            // #region again
            int again = db.jdbc.sql("""
                    UPDATE job_result SET result_text = ?, last_fence = ?
                    WHERE tenant_id = 'A' AND job_id = 'J1' AND last_fence <= ?
                    """).params("끝", 44, 44).update();
            // #endregion
            say("같은 번호도 받게 하면: 44번의 두 번째 %d행, 늦은 43번 %d행", again, db.jdbc.sql("UPDATE job_result SET result_text = 'E의 값', last_fence = 43 WHERE job_id = 'J1' AND last_fence <= 43").update());
        });
    }
    static void expire(Db db) { db.jdbc.sql("UPDATE job_lease SET expires_at = CURRENT_TIMESTAMP(6)").update(); }
}
