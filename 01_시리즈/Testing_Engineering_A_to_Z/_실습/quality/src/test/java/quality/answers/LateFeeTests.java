package quality.answers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LateFeeTests {
    // #region tests
    @Test void 안_늦으면_0원() { assertEquals(0, LateFee.price(0)); }
    @Test void 사흘_늦으면_300원() { assertEquals(300, LateFee.price(3)); }
    // #endregion
}
