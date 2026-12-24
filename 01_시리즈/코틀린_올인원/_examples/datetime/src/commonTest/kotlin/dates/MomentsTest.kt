package dates

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalDateTimeOffsetInfo
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.zoneinfo.Bundled

class MomentsTest {
    @Test
    fun oneMomentTwoClocks() {
        // region one-moment
        val start = Instant.parse("2026-12-24T11:00:00Z")

        assertEquals("2026-12-24T20:00", start.toLocalDateTime(seoul).toString())
        assertEquals("2026-12-24T06:00", start.toLocalDateTime(newYork).toString())
        // endregion
    }

    @Test
    fun oneClockTwoMoments() {
        // region new-year
        assertEquals("2026-12-31T15:00:00Z", newYearIn(seoul, 2027).toString())
        assertEquals("2027-01-01T05:00:00Z", newYearIn(newYork, 2027).toString())
        assertEquals(14.hours, newYearIn(newYork, 2027) - newYearIn(seoul, 2027))
        // endregion
    }

    @Test
    fun todayDependsOnPlace() {
        // region today
        val now = Instant.parse("2026-12-24T16:00:00Z")

        assertEquals(LocalDate(2026, 12, 25), now.toLocalDateTime(seoul).date)
        assertEquals(LocalDate(2026, 12, 24), now.toLocalDateTime(newYork).date)
        // endregion
    }

    @Test
    fun aDayIsNotAlways24Hours() {
        // region day-or-24-hours
        val saturday = LocalDateTime(2027, 3, 13, 9, 0).toInstant(newYork, TransitionHandler.REJECT_TRANSITIONS)

        val sameClock = saturday.plus(1, DateTimeUnit.DAY, newYork)
        val sameLength = saturday + 24.hours

        assertEquals("2027-03-14T09:00", sameClock.toLocalDateTime(newYork).toString())
        assertEquals("2027-03-14T10:00", sameLength.toLocalDateTime(newYork).toString())
        assertEquals(23.hours, sameClock - saturday)
        // endregion
    }

    @Test
    fun seoulHadSummerTime() {
        // region seoul-1988
        val skipped = seoul.offsetInfoFor(LocalDateTime(1988, 5, 8, 2, 30))
        val twice = seoul.offsetInfoFor(LocalDateTime(1988, 10, 9, 2, 30))

        assertIs<LocalDateTimeOffsetInfo.Gap>(skipped)
        assertIs<LocalDateTimeOffsetInfo.Overlap>(twice)
        // endregion
        assertTrue(seoul.transitionsAfter(Instant.parse("1988-12-01T00:00:00Z")).none())
    }

    @Test
    fun rulesCanChange() {
        // region rules-change
        val almaty = TimeZoneContext.Bundled.get("Asia/Almaty")
        val promised = LocalDateTime(2024, 3, 10, 9, 0)

        val savedIn2023 = promised.toInstant(UtcOffset(hours = 6))

        assertEquals("2024-03-10T08:00", savedIn2023.toLocalDateTime(almaty).toString())
        // endregion
        assertEquals(UtcOffset(hours = 6), almaty.offsetAt(Instant.parse("2024-02-01T00:00:00Z")))
        assertEquals(UtcOffset(hours = 5), almaty.offsetAt(Instant.parse("2024-04-01T00:00:00Z")))
    }
}
