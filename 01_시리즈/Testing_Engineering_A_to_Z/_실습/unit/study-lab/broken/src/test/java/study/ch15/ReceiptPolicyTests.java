package study.ch15;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import study.receipt.Receipt;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReceiptPolicyTests {
    // #region policy
    @ParameterizedTest(name = "{0}초는 {1}")
    @CsvSource({"0, 무료", "1, 200원", "600, 200원",
            "601, 400원", "1200, 400원", "1201, 600원"})
    void 약속한_요금이_적힌다(long over, String price) {
        String line = Receipt.line(over);
        assertEquals(price, line.substring(line.lastIndexOf(' ') + 1), line);
    }
    // #endregion
}
