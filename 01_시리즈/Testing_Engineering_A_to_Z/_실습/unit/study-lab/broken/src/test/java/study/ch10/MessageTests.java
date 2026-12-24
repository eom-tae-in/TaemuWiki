package study.ch10;

import org.junit.jupiter.api.Test;
import study.charge.Charge;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.*;

/** 모두 같은 결함을 봐요. 실패 메시지가 얼마나 알려주는지만 달라요. */
class MessageTests {
    /** 중복 부과가 생긴 원장이에요. 정답은 1구간 200원, 2구간 200원이에요. */
    static final List<Charge> LEDGER = List.of(new Charge(1, 200), new Charge(1, 200), new Charge(2, 200));

    // #region vague
    @Test void 참인지만_물어요() {
        assertTrue(LEDGER.size() == 2);
    }
    @Test void 개수를_비교해요() {
        assertEquals(2, LEDGER.size(), "원장 건수");
    }
    @Test void 내용을_비교해요() {
        assertThat(LEDGER).extracting(Charge::block, Charge::won)
                .containsExactly(tuple(1, 200L), tuple(2, 200L));
    }
    // #endregion
}
