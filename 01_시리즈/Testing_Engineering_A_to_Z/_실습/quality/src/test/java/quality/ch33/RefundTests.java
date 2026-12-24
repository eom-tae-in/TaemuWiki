package quality.ch33;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RefundTests {
    // #region one
    @Test void 멤버는_전액을_돌려받는다() {
        assertEquals(1_000, Refund.amount(1_000, true, false));
    }
    // #endregion
}
