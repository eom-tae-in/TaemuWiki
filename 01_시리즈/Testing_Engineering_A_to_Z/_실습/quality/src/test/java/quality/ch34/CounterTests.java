package quality.ch34;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CounterTests {
    // #region tests
    @Test void 시작한_구간마다_200원() {
        assertEquals(0, Counter.price(0));
        assertEquals(200, Counter.price(600));
        assertEquals(400, Counter.price(601));
    }
    @Test void 큰_쪽을_준다() {
        assertEquals(5, Counter.larger(5, 3));
        assertEquals(5, Counter.larger(3, 5));
        assertEquals(4, Counter.larger(4, 4));
    }
    // #endregion
}
