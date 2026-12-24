package gate;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import study.FeePolicy;

import static org.junit.jupiter.api.Assertions.*;

class FeeTests {
    @ParameterizedTest(name = "A01_초과 {0}초는 {1}원") @CsvSource({"0, 0", "1, 200", "600, 200", "601, 400", "1801, 800"})
    void 요금(long seconds, long won) { assertEquals(won, FeePolicy.price(seconds)); }
}
