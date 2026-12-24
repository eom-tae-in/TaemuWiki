package quality.answers;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class BusFareEdgeTests {
    // #region after
    @ParameterizedTest @CsvSource({"6, 0", "7, 1500", "64, 1500", "65, 0"})
    void 요금(int age, int won) { assertEquals(won, BusFare.price(age)); }
    // #endregion
}
