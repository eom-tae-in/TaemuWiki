package study.ch09;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReceiptTempDirTest {
    // #region temp
    @Test void 영수증_한_장을_쓰면_한_줄이다(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("receipt.csv");              // 이 테스트만의 새 폴더

        Receipts.append(file, "R1,200");

        assertEquals(1, Files.readAllLines(file).size());
    }                                                           // 끝나면 폴더째 지워요
    // #endregion
}
