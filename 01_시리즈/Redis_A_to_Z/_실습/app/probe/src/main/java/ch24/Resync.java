package ch24;

import io.lettuce.core.*;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import lab.*;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static lab.Lab.*;

/** Lettuce는 끊기면 알아서 다시 잇고 다시 구독해요. 그래도 놓친 것은 무엇이고, 어떻게 메우나요? */
public class Resync {
    static final String CH = "lab05:tenant:A", NOW = "lab05:{A:B17}:now";

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var road = new Relay(lab.port, 0)) {
            var client = RedisClient.create(RedisURI.create("127.0.0.1", road.port()));
            var heard = new CopyOnWriteArrayList<String>(); var screen = new String[]{"?"};
            var reader = client.connect().sync();
            // #region resync
            var radio = client.connectPubSub();
            radio.addListener(new RedisPubSubAdapter<>() {
                @Override public void message(String ch, String v) {
                    heard.add(v); screen[0] = v;
                }
                @Override public void subscribed(String ch, long n) {     // 다시 이을 때도 불려요
                    reader.getStatefulConnection().async().get(NOW)       // 원본에서 지금 값을 읽어요
                            .thenAccept(v -> screen[0] = v);
                }
            });
            radio.sync().subscribe(CH);
            // #endregion
            change(lab, "v8");
            pause(100); say("받은 소식 %s, 화면 %s", heard, screen[0]);
            road.refuse(true); road.cut();                               // 연결이 끊겨요
            pause(200);
            say("끊긴 동안 보낸 v9를 받은 연결: %d개", change(lab, "v9"));
            say("화면은 아직 %s", screen[0]);
            road.refuse(false);
            for (int i = 0; i < 100 && lab.cmd().pubsubNumsub(CH).get(CH) == 0; i++) pause(50);
            pause(200);
            say("저절로 다시 이은 뒤: 받은 소식 %s, 화면 %s", heard, screen[0]);
            change(lab, "v10"); pause(100);
            say("v10 뒤: 받은 소식 %s, 화면 %s", heard, screen[0]);
            check(List.of("v8", "v10"), List.copyOf(heard), "v9는 다시 오지 않아요");
            client.shutdown(0, 1, java.util.concurrent.TimeUnit.SECONDS);
        }
    }
    static long change(Lab lab, String v) { lab.cmd().set(NOW, v); return lab.cmd().publish(CH, v); }
}
