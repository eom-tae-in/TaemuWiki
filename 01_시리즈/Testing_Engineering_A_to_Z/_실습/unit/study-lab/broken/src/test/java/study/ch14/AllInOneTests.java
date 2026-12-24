package study.ch14;

import org.junit.jupiter.api.Test;
import study.desk.AllInOneReturn;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AllInOneTests {
    // #region all
    @Test void 정각에_반납하면_200원이다() throws Exception {
        Instant startedAt = Instant.now().minusSeconds(3600 + 600);        // 지금을 못 멈추니 거꾸로 맞춰요

        assertEquals(200, new AllInOneReturn().giveBack("R1", startedAt));
    }
    // #endregion
}
