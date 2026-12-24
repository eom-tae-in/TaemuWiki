package study.ch08;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import study.FeePolicy;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** @CsvSource의 글자가 숫자로 바뀌는 자리에서 생기는 일이에요. */
class CsvPitfalls {
    // #region pitfalls
    @ParameterizedTest(name = "칸이 남음: {0}초")
    @CsvSource("600, 200, 999")                 // 셋째 칸은 받을 곳이 없어요
    void extraColumn(long seconds, long won) { assertEquals(won, FeePolicy.price(seconds)); }

    @ParameterizedTest(name = "칸이 모자람: {0}초")
    @CsvSource("600")
    void missingColumn(long seconds, long won) { assertEquals(won, FeePolicy.price(seconds)); }

    @ParameterizedTest(name = "숫자가 아님: {0}초")
    @CsvSource("600, 2OO")                      // 0이 아니라 영문자 O예요
    void letterO(long seconds, long won) { assertEquals(won, FeePolicy.price(seconds)); }
    // #endregion
}
