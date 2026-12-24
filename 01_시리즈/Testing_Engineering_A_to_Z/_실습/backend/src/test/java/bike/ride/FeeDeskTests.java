package bike.ride;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.concurrent.*;

import static bike.ride.RideTest.Data.*;
import static bike.ride.RideTest.Times.at;
import static org.junit.jupiter.api.Assertions.*;

/** A05와 A06. 진짜 MySQL의 원장을 새로 읽어 확인해요. */
@SpringBootTest @RideTest
class FeeDeskTests {
    @Autowired FeeDesk fees;
    @Autowired ReturnDesk returns;
    @Autowired FeeLedger ledger;
    @Autowired RideTest.Hands clock;
    @Autowired JdbcClient jdbc;

    @BeforeEach void seed() { riding(jdbc); }

    // #region ledger
    void ledger(String charges, String corrections, int won) {
        assertAll(() -> assertEquals(charges, rows(jdbc, "fee_charge", "A"), "부과"),
                () -> assertEquals(corrections, rows(jdbc, "fee_correction", "A"), "보정"),
                () -> assertEquals(won, ledger.won("A", "R1"), "낼 돈"));
    }
    // #endregion

    // #region a05
    @Test void A05_둘이_함께_정산해도_구간마다_한_번이다() throws Exception {
        var ready = new CyclicBarrier(2);
        Callable<Void> work = () -> {
            ready.await(5, TimeUnit.SECONDS);
            fees.settle("A", "R1", at("10:05:00"));
            return null;
        };
        try (var two = Executors.newFixedThreadPool(2)) {
            var a = two.submit(work); var b = two.submit(work);
            a.get(10, TimeUnit.SECONDS); b.get(10, TimeUnit.SECONDS);
        }
        ledger("1:200", "", 200);
    }
    @Test void A05_정산이_한_번_쉬어도_빠진_구간을_채운다() {
        clock.set("10:15:40");                              // 10:05의 정산이 안 돌았어요
        returns.giveBack("A", "R1", at("10:15:37"));

        ledger("1:200 2:200", "", 400);
    }
    // #endregion

    // #region a06
    @Test void A06_늦은_반납이_두_번_와도_보정은_한_번이다() {
        fees.settle("A", "R1", at("10:31:00"));             // 반납을 모른 채 4구간
        ledger("1:200 2:200 3:200 4:200", "", 800);

        clock.set("10:32:00");
        returns.giveBack("A", "R1", at("10:15:37"));
        returns.giveBack("A", "R1", at("10:15:37"));        // 같은 통지가 또 와요

        ledger("1:200 2:200 3:200 4:200", "3:-200 4:-200", 400);
    }
    // #endregion
}
