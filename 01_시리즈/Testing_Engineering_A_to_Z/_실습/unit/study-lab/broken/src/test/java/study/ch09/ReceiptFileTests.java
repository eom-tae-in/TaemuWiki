package study.ch09;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 정해진 자리에 파일을 남겨요. 첫 실행은 통과하고, 두 번째 실행부터 실패해요. */
class ReceiptFileTests {
    // #region fixed
    @Test void 영수증_한_장을_쓰면_한_줄이다() throws IOException {
        Path file = Path.of(System.getProperty("java.io.tmpdir"), "receipt.csv");

        Receipts.append(file, "R1,200");

        assertEquals(1, Files.readAllLines(file).size());
    }
    // #endregion
}
