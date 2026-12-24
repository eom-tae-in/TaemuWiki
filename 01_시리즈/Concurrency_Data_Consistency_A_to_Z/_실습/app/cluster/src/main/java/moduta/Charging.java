package moduta;

import static moduta.Db.*;
import static moduta.FeeTable.at;

import java.util.concurrent.*;

/** T16: 스케줄러가 두 번 돌거나, 건너뛰거나, 반납을 늦게 알아도 요금이 맞을까요? */
class Charging {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            var c = new Charger(db); var now = at("10:31:00"); var back = at("10:15:37");
            try (var pods = Executors.newFixedThreadPool(2)) {
                int right = 0;
                for (int i = 0; i < 50; i++) {
                    db.run("fee.sql"); c.returned("R1", back);
                    var a = pods.submit(() -> c.charge("R1", now)); var b = pods.submit(() -> c.charge("R1", now));
                    if (a.get() + b.get() == 2 && c.net("R1") == 400) right++;
                }
                say("두 Pod가 동시에, 50번: 두 구간 400원 %d번", right); must(right == 50, "중복 없이");
            }
            db.run("fee.sql"); c.charge("R1", at("10:05:00"));
            say("10:05 실행: %s", c.books("R1"));
            c.returned("R1", back); int added = c.charge("R1", now);
            say("10:31 재개, 새로 넣은 구간 %d개: %s", added, c.books("R1"));
            say("한 번 더 실행, 새로 넣은 구간 %d개: %s", c.charge("R1", now), c.books("R1")); must(c.net("R1") == 400 && added == 1, "누락분만");
            db.run("fee.sql"); c.charge("R1", now);
            say("반납을 모르고 10:31 실행: %s", c.books("R1")); must(c.net("R1") == 800, "임시 800원");
            say("늦은 반납 통지, 보정 %d건: %s", c.returned("R1", back), c.books("R1")); must(c.net("R1") == 400, "순액 400원");
            say("같은 통지 또 도착, 보정 %d건: %s", c.returned("R1", back), c.books("R1")); must(c.net("R1") == 400, "그대로");
            try { c.returned("R1", at("10:20:00")); must(false, "거절"); } catch (IllegalStateException e) { say("다른 반납 시각이 도착: %s", e.getMessage()); }
            db.jdbc.sql("UPDATE fee_ledger SET amount = 300 WHERE block_no = 1").update();
            try { c.charge("R1", now); must(false, "거절"); } catch (IllegalStateException e) { say("같은 구간에 다른 금액: %s", e.getMessage()); }
        });
    }
}
