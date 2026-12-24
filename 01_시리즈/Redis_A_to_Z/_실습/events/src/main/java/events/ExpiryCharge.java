package events;

import io.lettuce.core.pubsub.RedisPubSubAdapter;
import lab.*;

import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** 10분 무료가 끝나면 요금을 붙여요. 만료 소식만 믿으면 몇 건이 빠지나요? */
public class ExpiryCharge {
    // #region scan
    static final String DUE = """
            INSERT INTO charge (ride_id, won)
            SELECT r.ride_id, 1000 FROM ride r
            LEFT JOIN charge c ON c.ride_id = r.ride_id
            WHERE r.free_until <= NOW(3) AND c.ride_id IS NULL
            """;
    // #endregion
    static void charge(Db db, String ride) { db.update("INSERT INTO charge VALUES (?, 1000)", ride); }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis("--notify-keyspace-events", "Ex"); var db = Db.mysql("rd25", 6)) {
            db.run("CREATE TABLE ride (ride_id VARCHAR(24) PRIMARY KEY, free_until DATETIME(3));\nCREATE TABLE charge (ride_id VARCHAR(24) PRIMARY KEY, won INT)");
            var twice = new AtomicInteger();
            var servers = new java.util.ArrayList<io.lettuce.core.pubsub.StatefulRedisPubSubConnection<String, String>>();
            for (int s = 0; s < 2; s++) {                                       // 서버 두 대가 모두 들어요
                var radio = lab.client().connectPubSub(); servers.add(radio);
                radio.addListener(new RedisPubSubAdapter<>() {
                    @Override public void message(String ch, String key) {
                        String ride = key.substring(key.lastIndexOf(':') + 1);
                        if (told(() -> { charge(db, ride); return "ok"; }).startsWith("오류")) twice.incrementAndGet();
                    }
                });
                radio.sync().subscribe("__keyevent@0__:expired");
            }
            for (int i = 1; i <= 10; i++) {
                String ride = String.format("R%02d", i); int ms = i * 150;
                db.update("INSERT INTO ride VALUES (?, DATE_ADD(NOW(3), INTERVAL ? MICROSECOND))", ride, ms * 1000);
                lab.cmd().psetex("lab05:{A}:free:" + ride, ms, "1");
            }
            pause(700); servers.forEach(r -> r.close());                         // 배포하느라 두 서버가 잠깐 꺼져요
            pause(400);
            say("모두 꺼져 있는 동안에도 만료는 계속돼요");
            for (int s = 0; s < 1; s++) {
                var radio = lab.client().connectPubSub();
                radio.addListener(new RedisPubSubAdapter<>() { @Override public void message(String ch, String key) { charge(db, key.substring(key.lastIndexOf(':') + 1)); } });
                radio.sync().subscribe("__keyevent@0__:expired");
            }
            pause(900);
            say("만료 소식으로 붙인 요금: %s건 / 10건, 두 서버가 함께 받아 막힌 중복 %d건", db.one("SELECT COUNT(*) FROM charge"), twice.get());
            say("빠진 것: %s", db.rows("SELECT ride_id FROM ride WHERE ride_id NOT IN (SELECT ride_id FROM charge) ORDER BY 1"));
            say("원본을 훑어 더한 것: %d건, 한 번 더 훑으면 %d건", db.update(DUE), db.update(DUE));
            say("요금: %s건", db.one("SELECT COUNT(*) FROM charge"));
            check("10", db.one("SELECT COUNT(*) FROM charge"), "모두 한 번씩");
        }
    }
}
