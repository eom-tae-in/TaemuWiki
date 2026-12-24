package study.ch01;

import org.junit.jupiter.api.Test;
import study.FeeUnderTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 다섯 다 600초를 넣지만, 하나만 틀린 요금을 알아채요. */
class EmptyTests {
    // #region empty
    @Test
    void 실행만_하고_묻지_않아요() {
        FeeUnderTest.price(600);                       // 검증문이 없어요
    }

    @Test
    void 자기_자신과_비교해요() {
        long won = FeeUnderTest.price(600);
        assertEquals(won, won);                        // 언제나 같아요
    }

    @Test
    void 실패를_삼켜요() {
        try {
            assertEquals(200, FeeUnderTest.price(600));
        } catch (AssertionError e) {
            System.out.println("    (로그) 이상한데? " + e.getMessage());
        }
    }
    // #endregion

    // #region real
    @Test
    void 정확히_600초를_초과하면_200원이다() {
        long won = FeeUnderTest.price(600);            // 실행

        assertEquals(200, won);                        // 검증
    }
    // #endregion

    @Test
    void 조건이_너무_느슨해요() {
        assertTrue(FeeUnderTest.price(600) > 0);       // 400원도 0보다 커요
    }
}
