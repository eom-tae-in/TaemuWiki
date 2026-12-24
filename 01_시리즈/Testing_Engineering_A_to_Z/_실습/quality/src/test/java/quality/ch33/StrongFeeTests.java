package quality.ch33;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import study.FeePolicy;

import static org.junit.jupiter.api.Assertions.*;

// #region strong
class StrongFeeTests {
    @ParameterizedTest @CsvSource({"0, 0", "1, 200", "600, 200", "601, 400"})
    void 요금이_맞다(long seconds, long won) {
        assertEquals(won, FeePolicy.price(seconds));
    }
    @Test void 음수는_거절한다() {
        assertThrows(IllegalArgumentException.class, () -> FeePolicy.price(-1));
    }
}
// #endregion
