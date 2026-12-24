package ch27;

import static lab.Lab.*;

import java.util.*;
import lab.*;

/** 대사: 반납 100건과 지급 원장을 맞춰 보고, 어긋난 것을 줄을 더해서 바로잡아요. 보정을 두 번 실행해도 한 번만 반영돼요. */
public class Reconcile {
    // #region compare
    static final String COMPARE = """
        WITH owed AS (SELECT tenant_id, ride_id, 200 AS points, returned_at AS at
                      FROM ride WHERE state = 'RETURNED'),
             paid AS (SELECT tenant_id, ride_id, sum(points) AS points, max(at) AS at
                      FROM (SELECT tenant_id, ride_id, points, paid_at AS at
                            FROM payout
                            UNION ALL
                            SELECT tenant_id, ride_id, points, made_at
                            FROM correction) x
                      GROUP BY 1, 2)
        SELECT ride_id, coalesce(o.points, 0) AS 줄_것, coalesce(p.points, 0) AS 준_것
        FROM owed o FULL JOIN paid p USING (tenant_id, ride_id)
        WHERE coalesce(o.points, 0) <> coalesce(p.points, 0)
          AND greatest(o.at, p.at) < now() - interval '10 minutes'   -- 아직 처리 중인 것은 빼요
        ORDER BY 1""";
    // #endregion

    public static void main(String[] args) throws Exception {
        try (var pg = new Pg("reconcile", "returns", "rewards", "correction")) {
            for (int i = 1; i <= 100; i++) { Returns.rent(pg, "A", "R" + i); if (i != 77) Rewards.apply(pg, Rewards.Event.of("A", "R" + i, "E" + i, 200, i)); }     // R77은 지급이 빠졌어요
            pg.run("UPDATE ride SET state = 'RETURNED', returned_at = now() - interval '1 hour'");
            pg.run("UPDATE ride SET state = 'RIDING', returned_at = NULL WHERE ride_id = 'R12'");                    // R12는 반납하지 않았는데 지급됐어요
            pg.run("UPDATE payout SET points = 900 WHERE ride_id = 'R50'");                                          // R50은 금액이 틀렸어요
            pg.run("UPDATE ride SET returned_at = now() WHERE ride_id = 'R99'"); pg.run("DELETE FROM payout WHERE ride_id = 'R99'"); pg.run("UPDATE payout SET paid_at = now() - interval '50 minutes'");       // R99는 방금 반납해서 아직 처리 중이에요
            var found = pg.rows(COMPARE);
            say("어긋난 것 %d건", found.size());
            for (String row : found) { var f = row.split(" "); say("  %s: 줄 것 %s점, 준 것 %s점 → %s", f[0], f[1], f[2], f[2].equals("0") ? "지급이 빠짐" : f[1].equals("0") ? "반납이 없는 지급" : "금액이 다름"); }
            for (int run = 1; run <= 2; run++) {
                int added = 0;
                for (String row : found) {
                    var f = row.split(" "); String ride = f[0]; int fix = Integer.parseInt(f[1]) - Integer.parseInt(f[2]);
                    // #region fix
                    String ticket = "2026-12-24:" + ride;       // 보정 건의 이름 = 대사한 날 + 대여
                    added += pg.run("""
                        INSERT INTO correction VALUES ('A', ?, ?, 'U1', ?, ?, '담당자')
                        ON CONFLICT DO NOTHING""", ticket, ride, fix, row);
                    // #endregion
                }
                say("보정 %d번째 실행 → 새로 더한 줄 %d", run, added);
            }
            say("다시 맞춰 보면 → 어긋난 것 %d건", pg.rows(COMPARE).size());
            say("원장의 R50은 그대로 → %s, 보정 %s", pg.rows("SELECT points FROM payout WHERE ride_id = 'R50'"), pg.rows("SELECT points FROM correction WHERE ride_id = 'R50'"));
        }
    }
}
