package ch39;

import static lab.Lab.*;

import java.util.*;
import lab.*;

/** 지급 토픽을 DB의 조회용 표로 옮겨요. 위치를 저장하기 전에 일꾼이 죽으면 같은 것을 또 넣어요. */
public class ToTable {
    // #region value
    /** 이 표에 넣으려면 칸의 이름과 타입이 값 안에 함께 있어야 해요. */
    static String withSchema(String event, String ride, int points) {
        return """
            {"schema": {"type": "struct", "optional": false, "fields": [
               {"field": "event_id", "type": "string", "optional": false},
               {"field": "ride_id",  "type": "string", "optional": false},
               {"field": "points",   "type": "int32",  "optional": false}]},
             "payload": {"event_id": "%s", "ride_id": "%s", "points": %d}}
            """.formatted(event, ride, points);
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        say("%s%s%s%s", wide("표에 넣는 방법", 26), wide("보낸 것", 10), wide("표의 줄", 10), "점수의 합");
        for (var way : new String[][] {{"넣기만(insert)", "insert", "none"}, {"있으면 고치기(upsert)", "upsert", "record_value"}}) {
            String topic = topic("payout", 1), name = group("sink");
            try (var pg = new Pg("sink", "connect"); var p = producer()) {
                if (way[1].equals("upsert")) pg.run("ALTER TABLE payout_view ADD PRIMARY KEY (event_id)");
                Connect.put(name, "payout-sink.json", "TOPIC", topic, "SCHEMA", pg.schema, "PORT", System.getenv("PG_PORT"), "PKMODE", way[2], "MODE", way[1]); Connect.running(name);
                for (int i = 1; i <= 10; i++) {                    // 한 건씩, 표에 보일 때까지 기다려요
                    int n = i; send(p, topic, 0, "A:R" + i, withSchema("E" + i, "R" + i, 200));
                    await(8, n + "번째 줄", () -> pg.number("SELECT count(*) FROM payout_view") == n);
                }
                Connect.kill();                                    // 위치 저장(실습에서는 10초마다)이 아직이에요
                check(saved("connect-" + name, topic, 0) == null, "벌써 저장했어요");
                Connect.boot(); Connect.running(name);
                for (int i = 11; i <= 12; i++) send(p, topic, 0, "A:R" + i, withSchema("E" + i, "R" + i, 200));
                await(60, "뒤의 두 건", () -> pg.number("SELECT count(*) FROM payout_view WHERE event_id IN ('E11','E12')") == 2);
                say("%s%s%s%d", wide(way[0], 26), wide("12", 10), wide(pg.number("SELECT count(*) FROM payout_view"), 10), pg.number("SELECT sum(points) FROM payout_view"));
                Connect.delete(name);
            }
        }
    }
}
