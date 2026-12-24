package ch31;

import io.lettuce.core.*;
import io.lettuce.core.pubsub.*;
import lab.*;

import java.util.concurrent.*;

import static lab.Lab.*;

/** 연결이 끊겼다는 신호조차 없이 길이 막혔어요. 구독자는 언제 알게 되나요? */
public class SilentCut {
    static StatefulRedisPubSubConnection<String, String> listen(RedisClient c, CopyOnWriteArrayList<String> heard) {
        var radio = c.connectPubSub();
        radio.addListener(new RedisPubSubAdapter<>() { @Override public void message(String ch, String m) { heard.add(m); } });
        radio.sync().subscribe("news");
        return radio;
    }
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var road = new Relay(lab.port, 0); var clock = Executors.newSingleThreadScheduledExecutor()) {
            var c = RedisClient.create(RedisURI.create("127.0.0.1", road.port())); var heard = new CopyOnWriteArrayList<String>();
            var radio = listen(c, heard);
            lab.cmd().publish("news", "1"); pause(100);
            road.swallowReplies(true);                                      // 길이 조용히 막혔어요
            long got = lab.cmd().publish("news", "2"); pause(1500);
            say("막힌 뒤 보낸 2: PUBLISH의 답 %d, 구독자가 받은 것 %s, 구독자의 연결 상태 %s", got, heard, radio.isOpen() ? "열려 있음" : "닫힘");

            // #region heartbeat
            clock.scheduleWithFixedDelay(() -> {
                try { radio.async().ping().get(500, TimeUnit.MILLISECONDS); }   // 살아 있나 물어요
                catch (Exception silent) { road.cut(); }                       // 답이 없으면 끊고 다시 이어요
            }, 0, 1, TimeUnit.SECONDS);
            // #endregion
            pause(600); road.swallowReplies(false);                         // 새 길은 멀쩡해요
            for (int i = 0; i < 60 && lab.cmd().pubsubNumsub("news").get("news") == 0; i++) pause(50);
            pause(1200); lab.cmd().publish("news", "3"); pause(100);
            say("안부를 물은 뒤 보낸 3: 구독자가 받은 것 %s", heard);
            clock.shutdownNow(); c.shutdown(0, 1, TimeUnit.SECONDS);
        }
    }
}
