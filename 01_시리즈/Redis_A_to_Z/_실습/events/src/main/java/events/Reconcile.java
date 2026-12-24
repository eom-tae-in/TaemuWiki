package events;

import io.lettuce.core.*;
import lab.*;

import java.util.Map;

import static lab.Lab.*;

/** 확인하기 전에 본문이 잘려 나갔어요. 원본의 반납과 지급 원장을 견줘 빠진 것을 찾아요. */
public class Reconcile {
    // #region lost
    static final String MISSING = """
            SELECT r.ride_id FROM returned_ride r
            LEFT JOIN reward w
              ON w.tenant_id = r.tenant_id AND w.ride_id = r.ride_id
             AND w.rule_name = 'RETURN'
            WHERE r.tenant_id = 'A' AND w.ride_id IS NULL
            ORDER BY r.ride_id
            """;
    // #endregion

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var db = Db.mysql("rd27r", 4).run(Rewards.TABLES).run(Rewards.SEED)) {
            db.run("CREATE TABLE returned_ride (tenant_id VARCHAR(8), ride_id VARCHAR(24), rider_id VARCHAR(24), PRIMARY KEY (tenant_id, ride_id));\nINSERT INTO returned_ride VALUES ('A','R1','U1'),('A','R2','U1')");
            var redis = lab.cmd(); var rewards = new Rewards(db);
            redis.xgroupCreate(XReadArgs.StreamOffset.from(Worker.STREAM, "0-0"), Worker.GROUP, XGroupCreateArgs.Builder.mkstream());
            redis.xadd(Worker.STREAM, new XAddArgs().id("1000-0"), Map.of("event", "E1", "ride", "R1", "points", "200"));
            var w1 = new Worker(redis, rewards, "w1"); w1.next();
            redis.xadd(Worker.STREAM, new XAddArgs().id("1001-0"), Map.of("event", "E2", "ride", "R2", "points", "200"));
            redis.xreadgroup(Consumer.from(Worker.GROUP, "w1"), XReadArgs.StreamOffset.lastConsumed(Worker.STREAM));   // 읽고 멈췄어요
            redis.xtrim(Worker.STREAM, false, 0);                                                       // 보존 한도가 너무 짧아요
            say("잘린 뒤: 확인 안 된 것 %d건, 본문 %d건", redis.xpending(Worker.STREAM, Worker.GROUP).getCount(), redis.xlen(Worker.STREAM));
            var w2 = new Worker(redis, rewards, "w2");
            say("w2가 넘겨받아 처리한 것: %d건, 이제 확인 안 된 것 %d건", w2.takeOver(0), redis.xpending(Worker.STREAM, Worker.GROUP).getCount());
            say("Streams만 보면 다 끝났어요. 원장은: %s", rewards.summary());
            var missing = db.rows(MISSING);
            say("반납했는데 지급이 없는 것: %s", missing);
            for (String ride : missing) say("   %s 다시 지급: %s", ride, rewards.handle("A", "fix-" + ride, ride, "U1", 200));
            say("남은 누락: %s, %s", db.rows(MISSING), rewards.summary());

            say("합계만 견주면");
            db.run("CREATE TABLE loose (ride_id VARCHAR(24), points INT);\nINSERT INTO loose VALUES ('R1',200),('R1',200)");
            say("   반납 2건 × 200 = 400점, 느슨한 원장의 합계 %s점. 같아 보여요", db.one("SELECT SUM(points) FROM loose"));
            say("   반납마다 견주면: %s", db.rows("SELECT CONCAT(r.ride_id, ' ', COUNT(l.ride_id), '건') FROM returned_ride r LEFT JOIN loose l ON l.ride_id = r.ride_id GROUP BY r.ride_id ORDER BY r.ride_id"));
        }
    }
}
