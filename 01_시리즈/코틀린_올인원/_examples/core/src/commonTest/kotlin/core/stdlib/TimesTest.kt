package core.stdlib

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TestTimeSource

class TimesTest {
    @Test
    fun durationsCarryTheirUnit() {
        assertEquals("1h 30m 뒤에 알려 드려요", remind(90.minutes))
        assertEquals(90.minutes, 1.5.hours)
        assertEquals("5m 30s", shortBreak.toString())
        assertEquals("1d 1h", 25.hours.toString())
        assertEquals(1.days, 24.hours)
        assertEquals(2.5, 5.seconds / 2.seconds)
        assertEquals("1시간 30분", 90.minutes.inKorean())
        assertEquals("PT1H30M", 90.minutes.toIsoString())
        assertEquals(90.minutes, Duration.parse("1h 30m"))
        assertNull(Duration.parseOrNull("90분"))
    }

    @Test
    fun wholeUnitsDropTheRest() {
        assertEquals(1, 1_999.milliseconds.inWholeSeconds)
        assertEquals(1, 90.minutes.inWholeHours)
    }

    // region ticket
    @Test
    fun theCodeStopsWorkingAfterThreeMinutes() {
        val time = TestTimeSource()
        val code = DoorCode(validFor = 3.minutes, source = time)
        time += 2.minutes
        assertTrue(code.opens())
        assertEquals(1.minutes, code.left())
        time += 1.minutes
        assertFalse(code.opens())
    }
    // endregion

    // region backwards
    @Test
    fun aCorrectedClockMakesTimeGoBackwards() {
        val clock = ScriptedClock("2026-12-24T09:00:10Z", "2026-12-24T08:59:40Z")
        assertEquals((-30).seconds, elapsedByWallClock(clock) { })
    }
    // endregion

    @Test
    fun receiptsUseTheGivenClock() {
        val receipt = pay("라테", ScriptedClock("2026-12-24T18:00:00+09:00"))
        assertEquals("2026-12-24T09:00:00Z", receipt.paidAt.toString())
        assertEquals(Instant.parse("2026-12-24T09:00:00Z"), receipt.paidAt)
    }
}
