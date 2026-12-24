package bike.ch28;

import bike.*;
import bike.approval.ApproveCommand;
import bike.race.Two;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.concurrent.*;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.*;

/** 먼저 잠그는 코드에 맞는 시험과 맞지 않는 시험. */
@SpringBootTest @Import({MySqlConfig.class, LockFirst.class})
class LockFirstTests {
    static final ApproveCommand U1 = new ApproveCommand("A", "U1", "k1", "B17"), U2 = new ApproveCommand("A", "U2", "k2", "B17");
    @Autowired LockFirst desk;
    @Autowired JdbcClient jdbc;
    @BeforeEach void seed() { Seed.reset(jdbc); }

    // #region never
    @Test void 잠근_뒤에_만나자고_하면_아무도_못_온다() throws Exception {
        var barrier = new CyclicBarrier(2);
        desk.whenLocked(() -> barrier.await(2, SECONDS));   // 둘 다 잠가야 열리는 배리어

        var told = Two.run(() -> desk.approve(U1), () -> desk.approve(U2));

        assertEquals(1, Two.count(told, "승인"), told.toString());
    }
    // #endregion

    // #region wait
    @Test void 첫째가_잠근_뒤_둘째를_보내고_기다리는지_본다() throws Exception {
        var firstLocked = new CountDownLatch(1);
        var go = new CountDownLatch(1);
        desk.whenLocked(() -> { firstLocked.countDown(); go.await(5, SECONDS); });

        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> Two.run1(() -> desk.approve(U1)));
            assertTrue(firstLocked.await(5, SECONDS), "첫째가 잠그지 못함");
            var second = workers.submit(() -> Two.run1(() -> desk.approve(U2)));
            DbWatch.untilWaiting(1);                        // 둘째가 정말 줄 앞에서 기다려요
            go.countDown();

            assertEquals(List.of("승인 R-k1 B17@8", "거절 BIKE_UNAVAILABLE"),
                    List.of(first.get(5, SECONDS), second.get(5, SECONDS)));
        }
    }
    // #endregion
}
