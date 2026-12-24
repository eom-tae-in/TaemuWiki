package ch27;

import static lab.Lab.*;

import java.util.*;
import lab.Pg;

/** F02: 증감 사건 한 건이 끝내 안 와요. 번호의 빈틈으로 알아내고, 원본에 다시 물어서 맞춰요. */
public class Missing {
    public static void main(String[] args) throws Exception {
        try (var pg = new Pg("missing")) {
            pg.run("CREATE TABLE dock_change (dock text, version int, change int, PRIMARY KEY (dock, version))");    // 원본 서비스의 원장
            pg.run("CREATE TABLE dock_view (dock text PRIMARY KEY, version int, bikes int)");                        // 우리가 만든 사본
            pg.run("INSERT INTO dock_view VALUES ('A:D1', 0, 5)");
            int[] change = {+1, +1, -1, +1, -1, +1};
            for (int v = 1; v <= change.length; v++) pg.run("INSERT INTO dock_change VALUES ('A:D1', ?, ?)", v, change[v - 1]);
            String topic = topic("missing", 1);
            try (var p = producer()) { for (int v = 1; v <= change.length; v++) if (v != 4) send(p, topic, 0, "A:D1", v + "," + change[v - 1]); }     // 4번은 발행되지 않았어요

            int plain = 5; for (var r : all(topic)) plain += Integer.parseInt(r.value().split(",")[1]);
            say("빈틈을 안 보면 → %d대, 원본 %s대", plain, truth(pg));
            for (var r : all(topic)) {
                int v = Integer.parseInt(r.value().split(",")[0]), c = Integer.parseInt(r.value().split(",")[1]);
                // #region gap
                // 바로 앞 번호까지 적용했을 때만 더해요
                int next = pg.run("""
                    UPDATE dock_view SET version = ?, bikes = bikes + ?
                    WHERE dock = ? AND version = ?""", v, c, r.key(), v - 1);
                if (next == 1) continue;
                long at = pg.number("SELECT version FROM dock_view WHERE dock = ?", r.key());
                if (v <= at) continue;                                         // 이미 반영된 옛것
                say("  %d번이 왔는데 우리는 %d번까지 → 빈틈. 원본에 다시 물어요", v, at);
                // 증감이 아니라 전체 상태로 바꿔요
                pg.run("""
                    UPDATE dock_view SET (version, bikes) =
                      (SELECT max(version), 5 + sum(change)
                       FROM dock_change WHERE dock = dock_view.dock)
                    WHERE dock = ?""", r.key());
                // #endregion
                say("  다시 물은 뒤 → %s", pg.rows("SELECT version || '번까지', bikes || '대' FROM dock_view"));
            }
            say("빈틈을 보면 → %s, 원본 %s대", pg.rows("SELECT version || '번까지', bikes || '대' FROM dock_view"), truth(pg));
        }
    }
    static String truth(Pg pg) throws Exception { return pg.rows("SELECT 5 + sum(change) FROM dock_change").get(0); }
}
