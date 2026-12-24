package events;

import io.lettuce.core.*;
import lab.*;

import java.util.Map;

import static lab.Lab.*;

/** w1이 지급을 커밋하고 확인하기 전에 죽어요. w2가 이어받으면 두 번 주나요? */
public class Takeover {
    public static class W1 {
        public static void main(String[] a) throws Exception {
            var client = RedisClient.create(RedisURI.create("127.0.0.1", Integer.parseInt(a[0])));
            var w = new Worker(client.connect().sync(), new Rewards(Db.attach(a[1])), "w1");
            if (a[2].equals("커밋 직후")) w.afterCommit = Lab::die;
            else { w.redis.xreadgroup(Consumer.from(Worker.GROUP, "w1"), XReadArgs.StreamOffset.lastConsumed(Worker.STREAM)); die(); }
            w.next();
        }
    }
    static String paid(Rewards r) { return r.summary().replaceFirst(".*?, ", ""); }
    static String pending(Worker w) { return w.redis.xpending(Worker.STREAM, Worker.GROUP).getCount() + "건 " + w.redis.xpending(Worker.STREAM, Worker.GROUP).getConsumerMessageCount(); }

    public static void main(String[] args) throws Exception {
        for (String when : new String[]{"읽은 직후", "커밋 직후"})
            try (var lab = Lab.redis(); var db = Db.mysql("rd27t", 4).run(Rewards.TABLES).run(Rewards.SEED)) {
                var redis = lab.cmd(); var rewards = new Rewards(db);
                redis.xgroupCreate(XReadArgs.StreamOffset.from(Worker.STREAM, "0-0"), Worker.GROUP, XGroupCreateArgs.Builder.mkstream());
                redis.xadd(Worker.STREAM, new XAddArgs().id("1000-0"), Map.of("event", "E1", "ride", "R1", "points", "200"));
                String code = ended(child(W1.class, lab.port, db.schema, when)).split(":")[0];
                var w2 = new Worker(redis, rewards, "w2");
                say("w1이 %s 죽음(코드 %s): %s, 확인 안 된 것 %s", when, code, paid(rewards), pending(w2));
                say("   새 메시지를 기다리는 w2: %s", w2.next());
                pause(500);
                int n = w2.takeOver(300);
                say("   0.3초 넘게 멈춘 것을 넘겨받으면: 처리 %d건, %s, 확인 안 된 것 %s", n, paid(rewards), pending(w2));
                check("1200", db.one("SELECT points FROM balance"), "한 번만 지급");
            }
    }
}
