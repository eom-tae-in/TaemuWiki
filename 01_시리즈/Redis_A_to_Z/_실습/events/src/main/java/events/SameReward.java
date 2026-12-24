package events;

import lab.*;

import java.util.*;

import static lab.Lab.*;

/** 같은 이벤트, 같은 보상의 다른 이벤트, 본문이 바뀐 이벤트를 차례로 받아요. */
public class SameReward {
    public static void main(String[] args) throws Exception {
        try (var db = Db.mysql("rd27", 20).run(Rewards.TABLES).run(Rewards.SEED)) {
            var r = new Rewards(db);
            String[][] in = {{"E1", "200"}, {"E1", "200"}, {"E2", "200"}, {"E1", "900"}};
            for (String[] e : in) say("%s, %s점 → %s   %s", e[0], e[1], pad(r.handle("A", e[0], "R1", "U1", Integer.parseInt(e[1])), 18), r.summary());
            say("격리한 것: %s", db.rows("SELECT event_id, seen_points, came_points FROM conflict"));

            var all = together(20, () -> r.handle("A", "E" + (int) (3 + Math.random() * 5), "R2", "U1", 200));
            var count = new TreeMap<String, Integer>(); all.forEach(s -> count.merge(s, 1, Integer::sum));
            say("작업자 20명이 반납 R2를 함께 처리: %s, 지급 %s건", count, db.one("SELECT COUNT(*) FROM reward WHERE ride_id='R2'"));
            check("1", db.one("SELECT COUNT(*) FROM reward WHERE ride_id='R2'"), "한 번만");
        }
    }
}
