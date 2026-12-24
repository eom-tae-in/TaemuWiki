package quality.ch32;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/** 무작위로 찾은 반례를 이름 붙여 고정해요. 이제 시드 없이도 늘 돌아요. */
class FixedCasesTests {
    // #region fee
    @ParameterizedTest(name = "초과 {0}초는 {1}원")
    @CsvSource({"1801, 800"})
    void 네_번째_구간도_더_받는다(long seconds, long won) {
        assertEquals(won, Fees.chosen().price(seconds));
    }
    // #endregion

    // #region book
    @Test void 여섯_번째_승인_뒤에도_처음_키를_기억한다() {
        var book = new ApprovalBook(Integer.getInteger("remember", 1_000_000));
        String first = book.approve("k1");
        for (int i = 2; i <= 6; i++) { book.giveBack(); book.approve("k" + i); }
        assertEquals(first, book.approve("k1"));        // 같은 키면 처음 답
    }
    // #endregion
}
