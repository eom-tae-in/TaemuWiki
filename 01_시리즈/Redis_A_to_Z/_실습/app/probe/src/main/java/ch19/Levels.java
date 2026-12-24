package ch19;

import io.lettuce.core.pubsub.RedisPubSubAdapter;
import lab.*;

import static lab.Lab.*;

/** 서버 A와 B가 저마다 L1을 들고 있어요. 바뀐 소식을 듣는 A와, 연결이 끊긴 B를 견줘요. */
public class Levels {
    static final String KEY = "lab05:{A:B17}:info", NEWS = "lab05:changed";

    public static void main(String[] args) throws Exception {
        try (var db = Db.mysql("rd19", 4); var lab = Lab.redis()) {
            var bikes = new Bikes(db);
            var a = new TwoLevel(lab.cmd(), 5000, 30_000); var b = new TwoLevel(lab.cmd(), 5000, 30_000);
            for (int i = 0; i < 100; i++) { a.read(KEY, () -> bikes.read("A", "B17")); b.read(KEY, () -> bikes.read("A", "B17")); }
            say("100번씩 읽은 뒤  A: 서버 안 %d, Redis %d, 원본 %d   B: 서버 안 %d, Redis %d, 원본 %d",
                    a.hitNear, a.hitShared, a.hitSource, b.hitNear, b.hitShared, b.hitSource);

            var radioA = listen(lab, a); var radioB = listen(lab, b);
            a.read(KEY, () -> bikes.read("A", "B17")); b.read(KEY, () -> bikes.read("A", "B17"));   // 둘 다 7을 들고 있어요
            radioB.close(); pause(100);                                   // B의 구독만 끊겨요
            bikes.approve("A", "B17", 7);                                 // 원본이 8이 되고
            lab.cmd().del(KEY);                                           // Redis를 지우고
            long heard = lab.cmd().publish(NEWS, KEY);                    // 서버들에게 알려요
            pause(100);
            say("바뀐 뒤: 소식을 들은 서버 %d대, A는 %s, B는 %s", heard,
                    TwoLevel.body(a.read(KEY, () -> bikes.read("A", "B17"))), TwoLevel.body(b.read(KEY, () -> bikes.read("A", "B17"))));
            listen(lab, b);                                               // 다시 이으면서 통째로 비워요
            say("B가 다시 이은 뒤: %s", TwoLevel.body(b.read(KEY, () -> bikes.read("A", "B17"))));
            check("8:HELD", TwoLevel.body(b.near.getIfPresent(KEY)), "B도 새 값");
        }
    }

    // #region listen
    static AutoCloseable listen(Lab lab, TwoLevel server) {
        var radio = lab.client().connectPubSub();
        radio.addListener(new RedisPubSubAdapter<>() {
            @Override public void message(String channel, String key) {
                server.near.invalidate(key);
            }
        });
        radio.sync().subscribe(NEWS);        // 먼저 듣기 시작하고
        server.near.invalidateAll();         // 그다음 비워요. 못 들은 것이 무엇인지 모르니까요
        return radio;
    }
    // #endregion
}
