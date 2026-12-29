package ch53;

import static lab.Lab.*;

import com.zaxxer.hikari.HikariDataSource;
import io.lettuce.core.*;
import io.lettuce.core.api.StatefulRedisConnection;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 3,000명이 2초 안에 자리 100개로 몰려요. 셋 중 하나는 잡고도 안 사요. 그 자리는 누구에게 갈까요?
 * 바로 받으면 그때 누른 사람에게, 번호표를 주면 다음 번호에게 가요.
 */
public class Line {
    static final int SEATS = 100, PEOPLE = 3_000; static final long GIVE_UP = 5_000;
    record Got(int seat, long number) {}
    static final AtomicInteger dbAsked = new AtomicInteger();

    /** 빈자리 하나를 잡아요. 없으면 null. */
    static Integer hold(HikariDataSource db, long number) throws SQLException {
        dbAsked.incrementAndGet();
        try (var c = db.getConnection()) {
            return one(c, "UPDATE seats SET state = 'HELD', number = ? WHERE id = (SELECT id FROM seats WHERE state = 'FREE' LIMIT 1 FOR UPDATE SKIP LOCKED) RETURNING id", number);
        }
    }
    static void end(HikariDataSource db, int seat, boolean buys) throws SQLException {
        try (var c = db.getConnection()) { write(c, "UPDATE seats SET state = ? WHERE id = ?", buys ? "SOLD" : "FREE", seat); }
    }

    // #region door
    /** 문지기. 50밀리초마다, 비어 있는 만큼만 문의 번호를 올려요 */
    static void openDoor(Connection c, StatefulRedisConnection<String, String> redis)
            throws SQLException {
        long left = one(c, "SELECT count(*) FROM seats WHERE state <> 'SOLD'");
        var r = redis.sync();
        long door = Long.parseLong(r.get("door")), out = Long.parseLong(r.get("out"));
        long inside = door - out;                          // 들어갔고 아직 안 나온 사람
        if (left > inside) r.incrby("door", left - inside);
    }
    // #endregion

    static void run(boolean line, HikariDataSource db, RedisClient client) throws Exception {
        dbAsked.set(0);
        try (var c = db.getConnection(); var redis = client.connect()) {
            write(c, "UPDATE seats SET state = 'FREE', number = NULL");
            redis.sync().mset(Map.of("ticket", "0", "door", "0", "out", "0"));
            var arrived = new AtomicLong(); var beat = Executors.newSingleThreadScheduledExecutor(); var sold = new AtomicInteger();
            if (line) beat.scheduleWithFixedDelay(() -> { try { openDoor(c, redis); } catch (Exception e) { e.printStackTrace(); } }, 0, 50, TimeUnit.MILLISECONDS);
            try (var crowd = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < PEOPLE; i++) {
                    int me = i;
                    crowd.submit(() -> {
                        var luck = new Random(me); long until = System.currentTimeMillis() + GIVE_UP;
                        // #region ticket
                        long number = line ? redis.sync().incr("ticket") : arrived.incrementAndGet();
                        // #endregion
                        Integer seat = null;
                        while (seat == null && System.currentTimeMillis() < until && sold.get() < SEATS) {
                            if (!line || Long.parseLong(redis.sync().get("door")) >= number) seat = hold(db, number);
                            if (seat == null) Thread.sleep(100 + luck.nextInt(400));                    // 다시 누르기, 다시 묻기
                        }
                        if (seat == null) return null;
                        Thread.sleep(200 + luck.nextInt(600)); boolean buys = luck.nextInt(3) > 0;     // 셋 중 하나는 안 사요
                        end(db, seat, buys); if (buys) sold.incrementAndGet(); if (line) redis.sync().incr("out");
                        return null;
                    });
                    if (i % 3 == 0) Thread.sleep(2);
                }
            }
            beat.shutdownNow();
            var numbers = rows(c, "SELECT number FROM seats WHERE state = 'SOLD' ORDER BY number").stream().mapToLong(Long::parseLong).toArray();
            long late = Arrays.stream(numbers).filter(n -> n > 200).count();
            say("  %s%s%s%s%s", pad(line ? "번호표" : "바로 받기", 14), pad(numbers.length + "석", 8), pad("%,d번".formatted(numbers[numbers.length - 1]), 20),
                pad(late + "명", 22), "%,d번".formatted(dbAsked.get()));
        }
    }

    public static void main(String[] args) throws Exception {
        var client = RedisClient.create(RedisURI.create("127.0.0.1", redisPort()));
        try (var db = pool(10)) {
            try (var c = db.getConnection()) { script(c, "DROP TABLE IF EXISTS seats; CREATE TABLE seats (id int PRIMARY KEY, state text NOT NULL, number bigint); INSERT INTO seats SELECT g, 'FREE' FROM generate_series(1, 100) g"); }
            say("[3,000명이 2초 안에. 자리 100개, 셋 중 하나는 잡고도 안 삼]");
            say("  %s%s%s%s%s", pad("방법", 14), pad("팔림", 8), pad("가장 늦은 번호", 20), pad("200번 뒤가 산 자리", 22), "DB에 자리를 물은 수");
            run(false, db, client); run(true, db, client);
        }
        client.shutdown();
    }
}
