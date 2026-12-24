package quality.answers;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class BusFareTests {
    // #region before
    @ParameterizedTest @CsvSource({"3, 0", "30, 1500", "70, 0"})
    void 요금(int age, int won) { assertEquals(won, BusFare.price(age)); }
    // #endregion
}
