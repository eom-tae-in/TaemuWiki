package study.ch10;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 대여가 끝난 뒤 상태, 금액, 이력을 함께 봐요. 셋 중 둘이 틀렸어요. */
class SeveralResultsTests {
    record Result(String state, long won, int charges) {}
    static final Result ACTUAL = new Result("RETURNED", 400, 2);       // 정답은 RETURNED, 200원, 1건

    // #region several
    @Test void 하나씩_물어요() {
        assertEquals("RETURNED", ACTUAL.state(), "상태");
        assertEquals(200, ACTUAL.won(), "금액");
        assertEquals(1, ACTUAL.charges(), "부과 건수");                 // 여기까지 오지 못해요
    }
    @Test void 한꺼번에_물어요() {
        assertAll("반납 결과",
                () -> assertEquals("RETURNED", ACTUAL.state(), "상태"),
                () -> assertEquals(200, ACTUAL.won(), "금액"),
                () -> assertEquals(1, ACTUAL.charges(), "부과 건수"));
    }
    // #endregion
}
