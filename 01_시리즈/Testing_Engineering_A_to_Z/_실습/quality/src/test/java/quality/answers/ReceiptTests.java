package quality.answers;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/** 연습문제 35. 내 컴퓨터에서는 통과하고 CI에서는 실패해요. */
class ReceiptTests {
    // #region receipt
    static String receipt(long won) { return String.format("%,d원", won); }
    static String fixed(long won) { return String.format(Locale.KOREA, "%,d원", won); }

    @Test void 천_단위에_쉼표를_찍는다() { assertEquals("1,200원", receipt(1_200)); }
    @Test void 지역을_정하면_어디서나_같다() { assertEquals("1,200원", fixed(1_200)); }
    // #endregion
}
