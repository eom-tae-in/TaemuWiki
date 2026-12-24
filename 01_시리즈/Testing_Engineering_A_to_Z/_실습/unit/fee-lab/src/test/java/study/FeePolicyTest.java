package study;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FeePolicyTest {
    // #region first
    @ParameterizedTest(name = "초과 {0}초의 요금은 {1}원")
    @CsvSource({
        "0, 0", "1, 200", "599, 200", "600, 200",
        "601, 400", "1199, 400", "1200, 400", "1201, 600"
    })
    void chargesOnlyStartedBlocks(long seconds, long won) {
        assertEquals(won, FeePolicy.price(seconds), "overSeconds=" + seconds);
    }

    @Test
    void rejectsNegativeOverage() {
        assertThrows(IllegalArgumentException.class, () -> FeePolicy.price(-1));
    }
    // #endregion

    @Test
    void matchesIndependentlyCountedStarts() {
        for (long s = 0; s <= 3600; s++) {
            long expected = 0;
            for (long start = 1; start <= s; start += 600) expected += 200;
            assertEquals(expected, FeePolicy.price(s), "overSeconds=" + s);
        }
    }
}
