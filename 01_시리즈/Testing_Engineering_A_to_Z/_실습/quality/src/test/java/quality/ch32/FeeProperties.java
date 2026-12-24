package quality.ch32;

import net.jqwik.api.*;
import net.jqwik.api.constraints.LongRange;

import static org.junit.jupiter.api.Assertions.*;

/** 정답표 대신 언제나 참인 성질을 적어요. {@code -Dfee=M5}처럼 결함을 켜요. */
class FeeProperties {
    final Fees fee = Fees.chosen();

    // #region count
    @Property void 시작한_구간을_하나씩_센_것과_같다(
            @ForAll @LongRange(max = 100_000) long seconds) {
        long counted = 0;
        for (long start = 1; start <= seconds; start += 600) counted += 200;
        assertEquals(counted, fee.price(seconds), "초과 " + seconds + "초");
    }
    // #endregion

    // #region more
    @Property void 더_오래_타면_더_싸지지_않는다(
            @ForAll @LongRange(max = 100_000) long seconds,
            @ForAll @LongRange(max = 3_600) long more) {
        assertTrue(fee.price(seconds) <= fee.price(seconds + more));
    }
    @Property void 십_분을_더_타면_200원이_더_나온다(
            @ForAll @LongRange(max = 100_000) long seconds) {
        assertEquals(fee.price(seconds) + 200, fee.price(seconds + 600));
    }
    @Property void 요금은_늘_200원의_배수다(
            @ForAll @LongRange(max = 100_000) long seconds) {
        assertEquals(0, fee.price(seconds) % 200);
    }
    // #endregion
}
