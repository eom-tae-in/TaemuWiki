package bike.ride;

import bike.reward.RewardDesk;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static bike.ride.RideTest.Data.*;
import static bike.ride.RideTest.Times.at;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 지급하기 직전에 작업자가 죽어요. 다시 켜면 빠진 보상이 나가야 해요. */
@SpringBootTest @RideTest
class RewardMissedTests {
    static class Died extends RuntimeException {}
    @Autowired ReturnDesk returns;
    @Autowired RewardRelay relay;
    @MockitoSpyBean RewardDesk desk;
    @Autowired RideTest.Hands clock;
    @Autowired RideTest.Numbers numbers;
    @Autowired JdbcClient jdbc;
    @Value("classpath:reward_audit.sql") Resource sql;

    @BeforeEach void seed() { riding(jdbc); numbers.restart(); clock.set("10:15:40"); }

    List<String> missing() throws Exception {
        return jdbc.sql(sql.getContentAsString(StandardCharsets.UTF_8)).query((r, i) -> "%s/%s 적음 %d, 보냄 표시 %d, 지급 %d".formatted(r.getString(1), r.getString(2), r.getInt(3), r.getInt(4), r.getInt(5))).list();
    }

    // #region missed
    @Test void 지급_직전에_죽어도_다시_켜면_나간다() throws Exception {
        returns.giveBack("A", "R1", at("10:15:37"));
        doThrow(new Died()).doCallRealMethod().when(desk).receive(any());

        assertThrows(Died.class, relay::deliver);           // 지급하기 직전에 죽음
        System.out.println("죽은 직후: " + missing());
        relay.deliver();                                    // 다시 켬

        assertEquals(List.of(), missing());
        assertEquals(1_200, points(jdbc, "A"));
    }
    // #endregion
}
