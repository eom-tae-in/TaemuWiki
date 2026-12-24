package study.ch09;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

// #region own
class OwnLedgerTest {
    final List<Integer> ledger = new ArrayList<>();             // static을 뺐을 뿐이에요
    // #endregion

    @Test void 처음에는_비어_있다() { assertEquals(0, ledger.size()); }
    @Test void 한_구간을_적으면_한_건이다() { ledger.add(200); assertEquals(1, ledger.size()); }
    @Test void 두_구간을_적으면_합계가_400원이다() {
        ledger.add(200);
        ledger.add(200);
        assertEquals(400, ledger.stream().mapToInt(won -> won).sum());
    }
}
