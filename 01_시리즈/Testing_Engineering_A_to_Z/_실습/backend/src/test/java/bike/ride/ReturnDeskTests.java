package bike.ride;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import static bike.ride.RideTest.Data.*;
import static bike.ride.RideTest.Times.at;
import static org.junit.jupiter.api.Assertions.*;

/** 반납. 두 지역에 같은 번호의 대여가 하나씩 있어요. */
@SpringBootTest @RideTest
class ReturnDeskTests {
    @Autowired ReturnDesk returns;
    @Autowired RideTest.Hands clock;
    @Autowired JdbcClient jdbc;

    @BeforeEach void seed() { riding(jdbc); clock.set("10:15:40"); }

    // #region tenant
    @Test void 다른_지역의_같은_번호는_건드리지_않는다() {
        returns.giveBack("B", "R1", at("10:15:37"));

        assertEquals("HELD 8", bike(jdbc, "A"), "A의 자전거");
        assertEquals("AVAILABLE 9", bike(jdbc, "B"), "B의 자전거");
        assertEquals("", rows(jdbc, "fee_charge", "A"), "A의 부과");
    }
    // #endregion
    @Test void 다른_시각의_통지가_또_오면_사람에게_알린다() {
        returns.giveBack("A", "R1", at("10:15:37"));
        assertThrows(ReturnDesk.DifferentTime.class, () -> returns.giveBack("A", "R1", at("10:20:00")));
        assertEquals("AVAILABLE 9", bike(jdbc, "A"));
        assertEquals(1, count(jdbc, "ride_outbox"));
    }
}
