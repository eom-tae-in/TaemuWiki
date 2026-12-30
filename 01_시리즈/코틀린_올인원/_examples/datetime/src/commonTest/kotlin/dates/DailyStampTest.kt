@file:OptIn(ExperimentalCoroutinesApi::class)

package dates

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.asClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.toInstant

// region clock
class MovingClock(private var now: Instant) : Clock {
    override fun now(): Instant = now

    fun advance(by: Duration) {
        now += by
    }
}

fun seoulTime(text: String): Instant =
    LocalDateTime.parse(text).toInstant(seoul, TransitionHandler.REJECT_TRANSITIONS)
// endregion

class DailyStampTest {
    @Test
    fun onceADay() {
        // region midnight
        val clock = MovingClock(seoulTime("2026-12-24T23:59"))
        val stamp = DailyStamp(clock, seoul)

        assertTrue(stamp.press())
        assertFalse(stamp.press())

        clock.advance(1.minutes)
        assertTrue(stamp.press())
        // endregion
        assertEquals(2, stamp.streak)
    }

    @Test
    fun zoneDecidesTheDay() {
        // region zone
        val clock = MovingClock(seoulTime("2026-12-25T08:59"))
        val here = DailyStamp(clock, seoul)
        val there = DailyStamp(clock, newYork)
        here.press()
        there.press()

        clock.advance(6.hours)

        assertFalse(here.press())
        assertTrue(there.press())
        // endregion
    }

    @Test
    fun streaks() {
        val clock = MovingClock(seoulTime("2026-12-31T10:00"))
        val stamp = DailyStamp(clock, seoul)
        stamp.press()
        clock.advance(1.days)
        stamp.press()
        assertEquals(2, stamp.streak)
        clock.advance(2.days)
        stamp.press()
        assertEquals(1, stamp.streak)
    }

    // region virtual
    @Test
    fun ringsAtEight() = runTest {
        val clock = testTimeSource.asClock(origin = seoulTime("2026-12-24T19:50"))
        var rang = false
        launch { remindAt(seoulTime("2026-12-24T20:00"), clock) { rang = true } }

        advanceTimeBy(9.minutes)
        assertFalse(rang)

        advanceTimeBy(1.minutes)
        runCurrent()
        assertTrue(rang)
    }
    // endregion

    // region table
    @Test
    fun renewalDays() {
        val joined = LocalDate(2024, 2, 29)
        val expected = mapOf(
            LocalDate(2026, 2, 27) to LocalDate(2026, 2, 28),
            LocalDate(2026, 2, 28) to LocalDate(2026, 2, 28),
            LocalDate(2026, 3, 1) to LocalDate(2027, 2, 28),
            LocalDate(2028, 1, 1) to LocalDate(2028, 2, 29),
        )
        for ((today, renewal) in expected) assertEquals(renewal, renewalDay(joined, today), "오늘이 $today")
    }
    // endregion
}
