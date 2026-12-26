package ch54;

import static kit.Kit.*;

import io.lettuce.core.*;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import java.sql.Connection;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** 소속을 캐시해 둔 서버 셋에 "끝났어요"라는 알림을 보내요. 하나는 알림이 올 때 잠깐 끊겨 있었어요. */
public class StaleWindow {
    static final String CHANNEL = "membership-ended", STREAM = "membership-events";
    static final long TTL = 2000, AFTER = 500, GAP = 300;      // 캐시 2초, 0.5초 뒤에 끝남, 0.3초 끊김
    static Connection db; static RedisClient redis;

    // #region cache
    /** 서버 한 대가 들고 있는 "이 사람은 소속이 있어요". */
    static class Server {
        record Kept(boolean active, long until) { }
        final Map<String, Kept> kept = new ConcurrentHashMap<>();

        boolean allows(String user) {
            var k = kept.get(user);
            if (k == null || System.currentTimeMillis() >= k.until()) {
                boolean now = "TRUE".equals(one(db, "SELECT active "
                        + "FROM membership WHERE user_id = ?", user));
                k = new Kept(now, System.currentTimeMillis() + TTL);
                kept.put(user, k);                  // 만료되면 원천에 다시 물음
            }
            return k.active();
        }
        void forget(String user) { kept.remove(user); }
        void connect() { }
        void disconnect() { }
    }
    // #endregion

    // #region pubsub
    /** 알림(Pub/Sub)으로 지워요. 끊긴 사이의 알림은 다시 오지 않아요. */
    static class ByPubSub extends Server {
        StatefulRedisPubSubConnection<String, String> line;
        @Override void connect() {
            line = redis.connectPubSub();
            line.addListener(new RedisPubSubAdapter<>() {
                @Override public void message(String channel, String user) {
                    forget(user);
                }
            });
            line.sync().subscribe(CHANNEL);
        }
        @Override void disconnect() { line.close(); }
    }
    // #endregion

    // #region stream
    /** 기록(Stream)으로 지워요. 어디까지 읽었는지 적어 두고 이어서 읽어요. */
    static class ByStream extends Server {
        volatile boolean on; String seen = "0-0"; Thread reader;
        @Override void connect() {
            on = true;
            reader = Thread.ofVirtual().start(() -> {
                try (var c = redis.connect()) {
                    while (on) for (var m : c.sync().xread(
                            XReadArgs.Builder.block(50),
                            XReadArgs.StreamOffset.from(STREAM, seen))) {
                        forget(m.getBody().get("user"));
                        seen = m.getId();
                    }
                }
            });
        }
        // #endregion
        @Override void disconnect() { on = false; try { reader.join(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    }

    static void tables() {
        db = h2("ch54");
        sql(db, "DROP ALL OBJECTS", "CREATE TABLE region (id VARCHAR(8) PRIMARY KEY, status VARCHAR(12) NOT NULL)",
                "CREATE TABLE membership (user_id VARCHAR(8), region VARCHAR(8), active BOOLEAN NOT NULL, PRIMARY KEY (user_id, region))",
                "CREATE TABLE bike (id VARCHAR(8) PRIMARY KEY, region VARCHAR(8) NOT NULL, rider VARCHAR(8))",
                "CREATE TABLE return_note (id INT GENERATED ALWAYS AS IDENTITY, bike VARCHAR(8) UNIQUE, rider VARCHAR(8), state VARCHAR(16))",
                "INSERT INTO region VALUES ('A', 'OPEN')", "INSERT INTO membership VALUES ('u1', 'A', TRUE), ('u2', 'A', TRUE)",
                "INSERT INTO bike VALUES ('B17', 'A', NULL), ('B18', 'A', NULL), ('B28', 'A', 'u2')");
    }

    // #region rent
    /** 대여 확정. 캐시를 보지 않고, 바꾸는 문장 안에서 지금 상태를 확인해요. */
    static int rent(String user, String bike) {
        return write(db, """
                UPDATE bike SET rider = ?
                 WHERE id = ? AND rider IS NULL
                   AND EXISTS (SELECT 1 FROM region r
                                 JOIN membership m ON m.region = r.id
                                WHERE r.id = bike.region AND r.status = 'OPEN'
                                  AND m.user_id = ? AND m.active)
                """, user, bike, user);
    }
    // #endregion
    // #region giveback
    /** 반납 접수. 지역이 멈췄어도 빌린 사람의 접수는 받아 둬요. */
    static int giveBack(String user, String bike) {
        return write(db, """
                INSERT INTO return_note (bike, rider, state)
                SELECT b.id, b.rider, 'WAITING' FROM bike b
                 WHERE b.id = ? AND b.rider = ?
                   AND NOT EXISTS (SELECT 1 FROM return_note n
                                    WHERE n.bike = b.id)
                """, bike, user);
    }
    // #endregion

    static void window() {
        String url = System.getenv("REDIS_URL"); if (url == null) { System.err.println("Redis가 없어요. 먼저 ./box up redis"); System.exit(2); }
        redis = RedisClient.create(url); var told = redis.connect().sync(); told.del(STREAM);
        var servers = new LinkedHashMap<String, Server>(); servers.put("1. 알림을 들은 서버", new ByPubSub()); servers.put("2. 알림이 올 때 끊겨 있던 서버", new ByPubSub()); servers.put("3. 똑같이 끊겼지만 기록을 이어 읽은 서버", new ByStream());
        servers.values().forEach(Server::connect); nap(200);
        servers.values().forEach(s -> s.allows("u1"));                         // 셋 다 캐시에 담음
        nap(AFTER); var all = new ArrayList<>(servers.values()); all.get(1).disconnect(); all.get(2).disconnect();
        write(db, "UPDATE membership SET active = FALSE WHERE user_id = 'u1'"); long ended = System.currentTimeMillis();
        long heard = told.publish(CHANNEL, "u1"); told.xadd(STREAM, Map.of("user", "u1"));
        say("캐시 %.1f초, 채운 지 %.1f초 뒤에 u1의 소속이 끝남. 알림을 받은 서버: %d대", TTL / 1000.0, AFTER / 1000.0, heard);
        int rented = rent("u1", "B17"); boolean cached = all.get(1).allows("u1");
        var last = new long[3]; boolean back = false;
        while (System.currentTimeMillis() < ended + TTL + 300) {
            if (!back && System.currentTimeMillis() > ended + GAP) { all.get(1).connect(); all.get(2).connect(); back = true; }
            for (int i = 0; i < 3; i++) if (all.get(i).allows("u1")) last[i] = System.currentTimeMillis() - ended;
            nap(5);
        }
        int[] w = {42, 14}; row(w, "서버", "옛 답으로 허락"); var names = List.copyOf(servers.keySet());
        for (int i = 0; i < 3; i++) row(w, names.get(i), last[i] < 100 ? "0.1초 안" : String.format("약 %.1f초", last[i] / 1000.0));
        say("\n끝난 직후, 2번 서버의 캐시: %s. 그때 대여를 확정하면: %d건", cached ? "소속 있음" : "소속 없음", rented);
        servers.values().forEach(Server::disconnect); redis.shutdown();
    }

    static void suspended() {
        int[] w = {42, 12, 12}; row(w, "하려는 일", "운영 중", "A 지역 중지 뒤");
        int open = rent("u1", "B17"); write(db, "UPDATE region SET status = 'SUSPENDED' WHERE id = 'A'");
        row(w, "u1이 새로 빌리기", open + "건", rent("u1", "B18") + "건");
        row(w, "u2가 빌려 둔 B28의 반납을 접수", "", giveBack("u2", "B28") + "건"); row(w, "u2가 같은 반납을 한 번 더 접수", "", giveBack("u2", "B28") + "건"); row(w, "u1이 u2의 B28을 반납 접수", "", giveBack("u1", "B28") + "건");
        say("\n접수한 반납: %s. 자물쇠가 잠긴 것을 확인할 때까지 기다려요", rows(db, "SELECT bike, rider, state FROM return_note"));
        say("중지 전에 빌린 자전거: %s", rows(db, "SELECT id, rider FROM bike WHERE rider IS NOT NULL ORDER BY id"));
    }

    public static void main(String[] args) {
        String only = args.length > 0 ? args[0] : "";
        if (!only.equals("J05")) { tables(); window(); }
        if (!only.equals("J04")) { if (only.isEmpty()) say(""); tables(); suspended(); }
        System.exit(0);
    }
}
