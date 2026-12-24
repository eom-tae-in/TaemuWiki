package study.ch11;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import study.charge.Rental;
import study.time.UsageFee;

import java.time.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UsageFeeTest {
    static final Instant START = at("09:00:37");

    // #region seven
    @ParameterizedTest(name = "{0}에 계산, 반납 {1}: 초과 {2}초, {3}원",
            quoteTextArguments = false)
    @CsvSource(nullValues = "모름", value = {
            "10:00:36, 모름, 0, 0",
            "10:00:37, 모름, 0, 0",
            "10:00:38, 모름, 1, 200",
            "10:10:37, 모름, 600, 200",
            "10:10:38, 모름, 601, 400",
            "10:31:00, 모름, 1823, 800",
            "10:31:00, 10:15:37, 900, 400"
    })
    void 정해진_시각의_요금(String now, String returned, long over, long won) {
        Clock clock = Clock.fixed(at(now), ZoneOffset.UTC);                 // 이 시각에 멈춘 시계
        Rental rental = rental(returned == null ? null : at(returned));

        assertEquals(over, new UsageFee(clock).overSeconds(rental));
        assertEquals(won, new UsageFee(clock).won(rental));
    }
    // #endregion

    // #region same
    @Test void 한국_시간으로_적어도_UTC로_적어도_같은_순간이다() {
        Instant seoul = OffsetDateTime.parse("2026-05-18T10:00:37+09:00").toInstant();
        Instant utc = Instant.parse("2026-05-18T01:00:37Z");

        assertEquals(utc, seoul);
        Clock inUtc = Clock.fixed(utc, ZoneOffset.UTC);
        Clock inSeoul = Clock.fixed(seoul, ZoneId.of("Asia/Seoul"));
        assertEquals(new UsageFee(inUtc).won(rental(null)),
                new UsageFee(inSeoul).won(rental(null)));
    }
    // #endregion

    @Test void 시작보다_이른_반납은_거절한다() {
        assertThrows(IllegalArgumentException.class, () -> rental(at("09:00:36")));
    }

    static Rental rental(Instant returnedAt) { return new Rental("R1", "U1", START, Duration.ofMinutes(60), returnedAt); }
    static Instant at(String koreanTime) { return OffsetDateTime.parse("2026-05-18T" + koreanTime + "+09:00").toInstant(); }
}
