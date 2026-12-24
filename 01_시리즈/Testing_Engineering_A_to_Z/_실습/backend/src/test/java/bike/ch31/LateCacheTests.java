package bike.ch31;

import bike.*;
import bike.approval.*;
import bike.cache.*;
import bike.cache.BikeCache.Seen;
import bike.race.Two;
import bike.unlock.UnlockPort;
import broken.ch31.DeleteOnly;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.sync.RedisCommands;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** D04. 7을 읽은 작업이 멈춘 사이에 8이 돼요. {@code -Dcache=delete}면 지우기만 해요. */
@SpringBootTest @Import(MySqlConfig.class)
@TestMethodOrder(MethodOrderer.MethodName.class)
class LateCacheTests {
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:8").withExposedPorts(6379);
    static RedisClient client;
    static RedisCommands<String, String> redis;
    @BeforeAll static void redis() {
        REDIS.start();
        client = RedisClient.create("redis://localhost:" + REDIS.getMappedPort(6379));
        redis = client.connect().sync();
    }
    @AfterAll static void stop() { client.shutdown(); REDIS.stop(); }

    @Autowired ApprovalDesk desk;
    @Autowired BikeRepository bikes;
    @Autowired JdbcClient jdbc;
    @MockitoBean UnlockPort lock;
    // #region prefix
    final String prefix = "bike:" + UUID.randomUUID() + ":";       // 키가 테스트마다 달라요
    // #endregion
    BikeCache cache;
    @BeforeEach void seed() {
        Seed.reset(jdbc);
        cache = "delete".equals(System.getProperty("cache")) ? new DeleteOnly(redis, prefix) : new BikeCache(redis, prefix);
    }
    Seen fromDb() {
        String[] now = Seed.bike(jdbc, "A", "B17").split(" ");
        return new Seen(now[0], Integer.parseInt(now[1]));
    }
    void approve(String rider) { desk.approve(new ApproveCommand("A", rider, "k-" + rider, "B17")); }

    // #region once
    @Test void a_지운_직후에_한_번_본다() {
        cache.put("B17", fromDb());
        approve("U1");
        cache.invalidate("B17", 8);
        assertEquals(Optional.empty(), cache.get("B17"));
    }
    // #endregion

    // #region late
    @Test void b_늦게_온_7은_들어가지_못한다() {
        Seen late = fromDb();                       // 7을 읽고 여기서 멈춘 작업이 있어요
        approve("U1");
        cache.invalidate("B17", 8);

        boolean stored = cache.put("B17", late);    // 멈췄던 작업이 이제야 넣어요

        assertFalse(stored, "7이 들어감");
        assertEquals(Optional.empty(), cache.get("B17"));
    }
    // #endregion

    // #region stale
    @Test void c_캐시가_낡아도_두_번_빌려주지_않는다() {
        Seen late = fromDb();
        approve("U1");
        redis.del(cache.key("B17"));                // 8을 기억하던 것까지 사라졌어요
        cache.put("B17", late);
        assertEquals(Optional.of(new Seen("AVAILABLE", 7)), cache.get("B17"));  // 낡은 화면

        assertEquals("거절 BIKE_UNAVAILABLE", Two.run1(() -> desk.approve(
                new ApproveCommand("A", "U2", "k2", "B17"))));
        assertEquals(1, Seed.approvals(jdbc));
        long left = cache.ttlMillis("B17");
        assertTrue(0 < left && left <= 30_000, "남은 시간 " + left);     // 낡은 채로 영원하지 않아요
    }
    // #endregion
}
