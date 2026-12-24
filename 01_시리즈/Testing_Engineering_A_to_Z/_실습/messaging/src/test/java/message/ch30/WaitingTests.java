package message.ch30;

import bike.reward.*;
import broken.ch30.EventOnlyDesk;
import message.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.concurrent.*;
import java.util.function.Function;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

/** 같은 대여의 보상 이벤트가 번호만 다르게 두 번 와요. {@code -Ddesk=event}면 두 번 다 줘요. */
@SpringBootTest(classes = MessageApp.class) @Import(Containers.class)
@TestMethodOrder(MethodOrderer.MethodName.class)
class WaitingTests {
    @Autowired JdbcClient jdbc;
    @Autowired ProducerFactory<String, String> producers;
    @Autowired ConsumerFactory<String, String> consumers;
    @Autowired RewardReader reader;
    @Autowired RewardDesk right;
    @Autowired PlatformTransactionManager tm;
    static final Duration FAR = Duration.ofSeconds(20);
    final CountDownLatch both = new CountDownLatch(2);
    Lane lane;
    Running worker;

    @BeforeEach void start() throws Exception {
        Wallet.seed(jdbc);
        lane = new Lane(producers);
        lane.send("U1", Lane.event("E1", "R1", 200));
        lane.send("U1", Lane.event("E2", "R1", 200));       // 번호만 다른 같은 일
        Function<RewardEvent, ?> desk = "event".equals(System.getProperty("desk")) ? new EventOnlyDesk(jdbc)::receive : right::receive;
        worker = new Running(lane, consumers, reader, e -> slow(desk, e), new TransactionTemplate(tm), RewardWorker.Order.valueOf(System.getProperty("order", "DB_먼저")));
    }
    Object slow(Function<RewardEvent, ?> desk, RewardEvent e) {
        try { Thread.sleep(400); } catch (InterruptedException x) { throw new IllegalStateException(x); }     // 일 하나에 0.4초
        return desk.apply(e);
    }
    @AfterEach void stop() throws Exception { worker.close(); lane.close(); }

    // #region sleep
    @Test void a_고정된_시간을_잔다() throws Exception {
        Thread.sleep(Integer.getInteger("sleep", 500));
        assertEquals(1_200, Wallet.points(jdbc));
    }
    // #endregion

    // #region once
    @Test void b_점수가_맞을_때까지_기다린다() {
        await().atMost(FAR).until(() -> Wallet.points(jdbc) == 1_200);
    }
    // #endregion

    // #region stay
    @Test void c_맞은_점수가_잠깐_이어지는지_본다() {
        await().atMost(FAR).during(Duration.ofMillis(200))
                .until(() -> Wallet.points(jdbc) == 1_200);
    }
    // #endregion

    // #region done
    @Test void d_끝까지_처리한_뒤에_본다() {
        await().atMost(FAR).until(lane::done);              // 적은 위치가 끝과 같아요
        assertEquals(1_200, Wallet.points(jdbc));
        assertEquals(2, Wallet.rows(jdbc, "inbox"));        // 둘 다 받았어요
    }
    // #endregion
}
