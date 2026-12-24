package bike.ride;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import static bike.ride.RideTest.Data.*;
import static org.junit.jupiter.api.Assertions.*;

/** 같은 대여의 보상 이벤트가 번호만 바뀌어 또 와요. */
@SpringBootTest @RideTest
class RewardOnceTests {
    @Autowired RideOutbox outbox;
    @Autowired RewardRelay relay;
    @Autowired RideBook book;
    @Autowired RideTest.Numbers numbers;
    @Autowired JdbcClient jdbc;

    @BeforeEach void seed() { riding(jdbc); numbers.restart(); }

    // #region reward
    @Test void 이벤트_번호가_새것이어도_대여마다_한_번이다() {
        Ride r1 = book.find("A", "R1").orElseThrow();
        outbox.reward(r1);                      // E1
        outbox.reward(r1);                      // E2, 같은 대여
        relay.deliver();

        assertEquals(1_200, points(jdbc, "A"), "점수");
        assertEquals(1, count(jdbc, "reward_grant"), "지급");
    }
    // #endregion
}
