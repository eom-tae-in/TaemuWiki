package bike.ride;

import broken.ride.Defects;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static bike.ride.RideTest.Times.at;
import static org.junit.jupiter.api.Assertions.*;

/** 요금 규칙. 스프링도 DB도 없이 돌아요. */
class FeeRuleTests {
    final FeeRule rule = Defects.rule();

    // #region rule
    @ParameterizedTest(name = "{0}에 보면 {2}구간 (반납 {1})",
            quoteTextArguments = false)
    @CsvSource({
        "10:00:37, 모름, 0", "10:00:38, 모름, 1",       // 무료가 끝나고 1초
        "10:10:37, 모름, 1", "10:10:38, 모름, 2",       // 정확히 600초, 601초
        "10:31:00, 모름, 4", "10:31:00, 10:15:37, 2"})  // 반납을 알면 그때까지만
    void 시작한_구간만_센다(String now, String returned, int blocks) {
        Long back = returned.equals("모름") ? null : (Long) at(returned);
        assertEquals(blocks, rule.blocks(at("09:00:37"), back, at(now)));
    }
    // #endregion
}
