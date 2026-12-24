package shop;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.time.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** 21-04 본문 4·5절의 예시 그대로. 세 군데는 보고 모양을 보려고 일부러 틀렸다. */
@DisplayName("할인 계산기")
class PriceCalculatorTest {
    static Clock at(String day) { return Clock.fixed(Instant.parse(day + "T03:00:00Z"), ZoneOffset.UTC); }
    PriceCalculator calc;

    @BeforeEach void 평일로() { calc = new PriceCalculator(at("2026-10-30")); }        // 금요일

    @Test @DisplayName("회원은 10% 할인")
    void member() { assertEquals(9_000, calc.finalPrice(10_000, true), "회원 할인"); }

    @Test void 음수_가격은_거부() {
        var e = assertThrows(IllegalArgumentException.class, () -> calc.finalPrice(-1, false));
        assertEquals("가격은 0 이상", e.getMessage());
    }

    @Test void 영수증_항목_둘이_틀림() {
        var r = calc.receipt(10_000, true);
        assertAll("영수증",
                () -> assertEquals(10_000, r.listPrice()),
                () -> assertEquals(2_000, r.discount(), "할인액"),        // 일부러 틀림
                () -> assertEquals(8_000, r.total(), "합계"));           // 일부러 틀림
    }

    @Nested @DisplayName("주말에는")
    class Weekend {
        @BeforeEach void 토요일로() { calc = new PriceCalculator(at("2026-10-31")); }
        @Test void 추가_할인() { assertEquals(7_000, calc.finalPrice(10_000, true)); }
    }

    @ParameterizedTest(name = "{index}: {0}원, 회원={1} → {2}원")
    @CsvSource({ "0, true, 0", "999, true, 900", "10000, false, 10000", "10000, true, 9000" })   // 둘째 줄이 일부러 틀림
    void 할인_표(long price, boolean member, long expected) { assertEquals(expected, calc.finalPrice(price, member)); }

    @ParameterizedTest @MethodSource("주말_사례")
    void 주말(LocalDate day, long expected) { assertEquals(expected, new PriceCalculator(at(day.toString())).finalPrice(10_000, true)); }
    static Stream<Arguments> 주말_사례() {
        return Stream.of(Arguments.of(LocalDate.of(2026, 10, 31), 7_000L), Arguments.of(LocalDate.of(2026, 11, 1), 7_000L));
    }

    @Test void 윈도에서만() { Assumptions.assumeTrue(System.getProperty("os.name").startsWith("Windows"), "윈도가 아님"); }

    @Test @Disabled("환불 정책이 정해지면") void 환불() { }
}
