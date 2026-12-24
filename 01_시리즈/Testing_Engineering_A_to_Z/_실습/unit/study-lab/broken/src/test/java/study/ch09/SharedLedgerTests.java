package study.ch09;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

// #region shared
class SharedLedgerTests {
    static final List<Integer> LEDGER = new ArrayList<>();      // 세 테스트가 같이 써요

    @Test void 처음에는_비어_있다() {
        assertEquals(0, LEDGER.size());
    }
    @Test void 한_구간을_적으면_한_건이다() {
        LEDGER.add(200);
        assertEquals(1, LEDGER.size());
    }
    @Test void 두_구간을_적으면_합계가_400원이다() {
        LEDGER.add(200);
        LEDGER.add(200);
        assertEquals(400, LEDGER.stream().mapToInt(won -> won).sum());
    }
}
// #endregion
