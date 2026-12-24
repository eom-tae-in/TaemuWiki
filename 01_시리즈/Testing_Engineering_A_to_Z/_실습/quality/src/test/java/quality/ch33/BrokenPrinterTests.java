package quality.ch33;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BrokenPrinterTests {
    // #region broken
    @Test void 프린터가_고장_나면_알린다() {
        assertThrows(IllegalStateException.class, () -> Refund.receipt(1_000,
                text -> { throw new IllegalStateException("종이 없음"); }));
    }
    // #endregion
}
