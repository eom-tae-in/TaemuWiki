package bike.ch31;

import bike.cache.*;
import bike.cache.BikeCache.Seen;
import io.lettuce.core.RedisClient;
import io.lettuce.core.pubsub.*;
import org.junit.jupiter.api.*;
import org.testcontainers.containers.GenericContainer;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/** 알림을 받는 연결이 끊겨 "바뀌었다"는 말을 놓쳐요. */
@TestMethodOrder(MethodOrderer.MethodName.class)
class MissedNewsTests {
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:8").withExposedPorts(6379);
    static RedisClient client;
    @BeforeAll static void redis() { REDIS.start(); client = RedisClient.create("redis://localhost:" + REDIS.getMappedPort(6379)); }
    @AfterAll static void stop() { client.shutdown(); REDIS.stop(); }

    static class HandClock extends Clock {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        void pass(int seconds) { now = now.plusSeconds(seconds); }
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId z) { return this; }
    }
    final HandClock clock = new HandClock();
    final LocalBikes local = new LocalBikes(clock);
    final String channel = "changed-" + UUID.randomUUID();
    final CountDownLatch heard = new CountDownLatch(1);
    volatile Seen db = new Seen("AVAILABLE", 7);
    StatefulRedisPubSubConnection<String, String> ear;

    @BeforeEach void listen() {
        ear = client.connectPubSub();
        ear.addListener(new RedisPubSubAdapter<>() {
            @Override public void message(String ch, String bike) { local.changed(bike); heard.countDown(); }
        });
        ear.sync().subscribe(channel);
        assertEquals(7, local.get("B17", () -> db).version());
    }
    @AfterEach void close() { ear.close(); }

    long tell() { try (var c = client.connect()) { return c.sync().publish(channel, "B17"); } }

    // #region heard
    @Test void a_알림을_받으면_바로_새것을_본다() throws Exception {
        db = new Seen("HELD", 8);
        assertEquals(1, tell());                                // 들은 연결이 하나
        assertTrue(heard.await(5, TimeUnit.SECONDS));
        assertEquals(8, local.get("B17", () -> db).version());
    }
    // #endregion
    // #region missed
    @Test void b_알림을_놓치면_5초까지_낡은_것을_본다() {
        ear.close();                                            // 연결이 끊긴 사이
        db = new Seen("HELD", 8);
        assertEquals(0, tell());                                // 들은 연결이 없어요
        clock.pass(4);
        assertEquals(7, local.get("B17", () -> db).version());  // 아직 낡았어요
        clock.pass(1);
        assertEquals(8, local.get("B17", () -> db).version());  // 5초가 지나면 다시 읽어요
    }
    // #endregion
}
