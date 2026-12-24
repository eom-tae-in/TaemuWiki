package moduta;

import static moduta.Db.*;

import com.github.benmanes.caffeine.cache.*;
import io.lettuce.core.pubsub.*;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/** 서버마다 가진 캐시를 "지워 주세요" 방송으로 맞춰요. 방송을 듣지 못한 서버는? */
class LostNotice {
    static final String CHANNEL = "bike-changed";
    static class Server implements AutoCloseable {
        final Cache<String, String> local = Caffeine.newBuilder().expireAfterWrite(Duration.ofSeconds(3)).build();
        final RedisLock x = new RedisLock(); final BikeCache origin; StatefulRedisPubSubConnection<String, String> radio; final AtomicInteger heard = new AtomicInteger();
        Server(Db db) { origin = new BikeCache(db, x); listen(); }
        // #region listen
        /** 다시 이을 때마다 통째로 비워요. 못 들은 것이 무엇인지 모르니까요. */
        void listen() {
            radio = x.client.connectPubSub();
            radio.addListener(new RedisPubSubAdapter<>() {
                @Override public void message(String channel, String key) {
                    local.invalidate(key);
                    heard.incrementAndGet();                             // 기록
                }
            });
            radio.sync().subscribe(CHANNEL);
            local.invalidateAll();
        }
        // #endregion
        String read() { return local.get("B17", k -> origin.fromDb()); }
        @Override public void close() { x.close(); }
    }
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("schema.sql");
            try (var a = new Server(db); var c = new Server(db)) {
                a.read(); c.read(); c.radio.close();                                         // C의 구독만 끊김
                a.origin.hold(); long told = a.x.redis.publish(CHANNEL, "B17"); Thread.sleep(200);
                say("자전거가 바뀜: 방송을 들은 서버 %d대, A가 보는 값 %s, C가 보는 값 %s", told, a.read(), c.read()); must(c.read().equals("7:AVAILABLE") && a.read().equals("8:HELD"), "C만 옛값");
                c.listen(); say("C가 다시 이으며 비우면: %s", c.read()); must(c.read().equals("8:HELD"), "새 값");
                c.radio.close(); db.jdbc.sql("UPDATE bike SET bike_state = 'AVAILABLE', version_no = 9 WHERE tenant_id = 'A' AND bike_id = 'B17'").update(); a.x.redis.publish(CHANNEL, "B17"); String soon = c.read(); Thread.sleep(3200);
                say("끊긴 줄 모르고 3초가 지나면(유효기간): 바로는 %s, 3초 뒤 %s", soon, c.read()); must(c.read().equals("9:AVAILABLE"), "유효기간이 구해요");
            }
        });
    }
}
