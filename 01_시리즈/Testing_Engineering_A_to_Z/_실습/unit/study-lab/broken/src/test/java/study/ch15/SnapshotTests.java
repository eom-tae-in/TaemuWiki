package study.ch15;

import org.junit.jupiter.api.Test;
import study.receipt.Receipt;

import java.nio.file.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 지금 나오는 글을 파일에 적어 두고 비교해요. -Dapproved로 파일을, -Dreceipt로 구현을 골라요. */
class SnapshotTests {
    static final Path APPROVED = Path.of("broken/src/test/resources", System.getProperty("approved", "receipt.legacy.txt"));

    // #region snapshot
    @Test void 영수증_글이_적어_둔_것과_같다() throws Exception {
        List<String> approved = Files.readAllLines(APPROVED);
        List<String> changed = new ArrayList<>();
        long[] over = {0, 1, 599, 600, 601, 1199, 1200, 1201};

        for (int i = 0; i < over.length; i++) {
            String now = Receipt.line(over[i]);
            if (!now.equals(approved.get(i)))
                changed.add("- " + approved.get(i) + "\n+ " + now);
        }

        assertEquals("", String.join("\n", changed), changed.size() + "줄이 달라요");
    }
    // #endregion
}
