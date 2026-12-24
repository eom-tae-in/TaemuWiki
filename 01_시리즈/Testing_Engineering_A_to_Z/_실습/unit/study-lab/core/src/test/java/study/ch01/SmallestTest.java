package study.ch01;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import study.FeePolicy;

import static org.junit.jupiter.api.Assertions.assertEquals;

// #region smallest
class SmallestTest {
    @Test
    @DisplayName("정확히 600초를 초과 이용하면 200원이다")
    void exactly600SecondsCosts200Won() {
        // 준비(Arrange): 무료 시간을 600초 넘긴 대여
        long overSeconds = 600;

        // 실행(Act): 검사받는 함수를 한 번 부른다
        long won = FeePolicy.price(overSeconds);

        // 검증(Assert): 약속에서 온 200과 비교한다
        assertEquals(200, won);
    }
}
// #endregion
