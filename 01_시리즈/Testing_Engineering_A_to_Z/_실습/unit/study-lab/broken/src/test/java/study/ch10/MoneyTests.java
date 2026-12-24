package study.ch10;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MoneyTests {
    // #region money
    @Test void 소수를_double로_더하면() {
        assertEquals(0.3, 0.1 + 0.2);
    }
    @Test void 자릿수가_다른_BigDecimal을_equals로() {
        assertEquals(new BigDecimal("200"), new BigDecimal("200.00"));
    }
    @Test void 자릿수가_다른_BigDecimal을_크기로() {
        assertThat(new BigDecimal("200.00")).isEqualByComparingTo("200");
    }
    @Test void 오차를_1까지_봐주면() {
        assertThat(199.0).isCloseTo(200.0, within(1.0));               // 1원이 모자란데 통과해요
    }
    // #endregion
}
