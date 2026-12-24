package quality.ch33;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import study.FeePolicy;

import static org.junit.jupiter.api.Assertions.*;

// #region weak
class WeakFeeTests {
    @ParameterizedTest @ValueSource(longs = {0, 1, 600, 601})
    void 요금이_음수가_아니다(long seconds) {
        assertTrue(FeePolicy.price(seconds) >= 0);      // 무엇을 돌려줘도 거의 참이에요
    }
    @Test void 음수도_부르면_끝난다() {
        try { FeePolicy.price(-1); } catch (Exception ignored) { }
    }
}
// #endregion
