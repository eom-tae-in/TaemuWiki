package events;

import io.lettuce.core.*;
import lab.*;

import java.util.Map;

import static lab.Lab.*;

/** 점수 칸이 깨진 메시지가 하나 섞였어요. 몇 번 해 보고 어디로 보내나요? */
public class Poison {
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var db = Db.mysql("rd27p", 4).run(Rewards.TABLES).run(Rewards.SEED)) {
            var redis = lab.cmd(); var w = new Worker(redis, new Rewards(db), "w1");
            redis.xgroupCreate(XReadArgs.StreamOffset.from(Worker.STREAM, "0-0"), Worker.GROUP, XGroupCreateArgs.Builder.mkstream());
            redis.xadd(Worker.STREAM, new XAddArgs().id("1-0"), Map.of("event", "E1", "ride", "R1", "points", "200"));
            redis.xadd(Worker.STREAM, new XAddArgs().id("2-0"), Map.of("event", "E2", "ride", "R2", "points", "이백"));
            redis.xadd(Worker.STREAM, new XAddArgs().id("3-0"), Map.of("event", "E3", "ride", "R3", "points", "200"));
            for (int i = 0; i < 3; i++) say("읽어서 처리: %s", told(w::next));
            for (int i = 2; i <= 4; i++) {
                pause(60);
                w.takeOver(50);
                long left = redis.xpending(Worker.STREAM, Worker.GROUP).getCount();
                say("%d번째 배달 뒤: 확인 안 된 것 %d건%s, 격리된 것 %d건", i, left, left == 0 ? "" : ", 배달 횟수 " + w.deliveries("2-0"), redis.xlen(Worker.DEAD));
                if (left == 0) break;
            }
            say("격리된 메시지: %s", new java.util.TreeMap<>(redis.xrange(Worker.DEAD, Range.unbounded()).getFirst().getBody()));
            say("%s", w.rewards.summary());
        }
    }
}
