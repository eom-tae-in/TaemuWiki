package events;

import io.lettuce.core.*;
import lab.*;

import java.util.Map;
import java.util.concurrent.*;

import static lab.Lab.*;

/** w1은 죽지 않았어요. 느릴 뿐이에요. 기다리는 시간을 너무 짧게 잡으면 둘이 함께 처리해요. */
public class StillAlive {
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var db = Db.mysql("rd27s", 6).run(Rewards.TABLES).run(Rewards.SEED); var pool = Executors.newFixedThreadPool(2)) {
            var rewards = new Rewards(db);
            lab.cmd().xgroupCreate(XReadArgs.StreamOffset.from(Worker.STREAM, "0-0"), Worker.GROUP, XGroupCreateArgs.Builder.mkstream());
            lab.cmd().xadd(Worker.STREAM, new XAddArgs().id("1000-0"), Map.of("event", "E1", "ride", "R1", "points", "200"));
            var got = lab.cmd().xreadgroup(Consumer.from(Worker.GROUP, "w1"), XReadArgs.StreamOffset.lastConsumed(Worker.STREAM)).getFirst();
            var slow = pool.submit(() -> {                                  // w1은 0.6초 걸려요
                pause(600);
                return new Worker(lab.connect().sync(), rewards, "w1") { }.handle(got);
            });
            pause(200);
            var w2 = new Worker(lab.connect().sync(), rewards, "w2");
            say("0.1초만 기다리고 넘겨받은 w2: %d건 처리, %s", w2.takeOver(100), rewards.summary());
            say("늦게 끝난 w1: %s, %s", slow.get(), rewards.summary());
        }
    }
}
