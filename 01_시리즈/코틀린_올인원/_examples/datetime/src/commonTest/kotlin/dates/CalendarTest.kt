package dates

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.YearMonth
import kotlinx.datetime.atTime
import kotlinx.datetime.format
import kotlinx.datetime.next
import kotlinx.datetime.parseOrNull
import kotlinx.datetime.periodUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.yearMonth
import kotlinx.datetime.zoneinfo.Bundled
import kotlinx.serialization.json.Json

class CalendarTest {
    @Test
    fun parts() {
        // region parts
        val day = LocalDate(2026, 12, 24)

        assertEquals(DayOfWeek.THURSDAY, day.dayOfWeek)
        assertEquals(LocalDate(2026, 12, 31), day.yearMonth.lastDay)
        assertEquals("2026-12-24T20:00", day.atTime(LocalTime(20, 0)).toString())
        // endregion
        assertEquals(LocalDate(2026, 12, 31), day.next(DayOfWeek.THURSDAY))
    }

    @Test
    fun dDays() {
        // region d-day
        val today = LocalDate(2026, 12, 24)

        assertEquals("D-7", dDay(today, LocalDate(2026, 12, 31)))
        assertEquals("D-DAY", dDay(today, today))
        assertEquals("D+1", dDay(today, LocalDate(2026, 12, 23)))
        // endregion
    }

    @Test
    fun monthEnds() {
        // region payments
        val first = LocalDate(2027, 1, 31)

        assertEquals("[2027-01-31, 2027-02-28, 2027-03-31]", paymentDays(first, 3).toString())

        val february = first.plus(1, DateTimeUnit.MONTH)
        assertEquals("2027-03-28", february.plus(1, DateTimeUnit.MONTH).toString())
        // endregion
    }

    @Test
    fun thursdays() {
        assertEquals(listOf(7, 14, 21, 28), meetingDays(YearMonth(2027, 1)).map { it.day })
    }

    @Test
    fun periods() {
        val joined = LocalDate(2025, 10, 30)
        assertEquals(DatePeriod(years = 1, months = 1, days = 24), joined.periodUntil(LocalDate(2026, 12, 24)))
    }

    @Test
    fun missingTime() {
        // region handlers
        val missing = LocalDateTime(2027, 3, 14, 2, 30)

        fun resolved(handler: TransitionHandler) = missing.toInstant(newYork, handler).toLocalDateTime(newYork).time

        assertEquals(LocalTime(3, 30), resolved(TransitionHandler.USE_OFFSET_BEFORE))
        assertEquals(LocalTime(3, 0), resolved(TransitionHandler.FIND_EARLIEST_VALID_TIME))
        assertFailsWith<IllegalArgumentException> { resolved(TransitionHandler.REJECT_TRANSITIONS) }
        // endregion
    }

    @Test
    fun repeatedTime() {
        val twice = LocalDateTime(2027, 11, 7, 1, 30)
        assertEquals("2027-11-07T05:30:00Z", twice.toInstant(newYork, TransitionHandler.USE_OFFSET_BEFORE).toString())
        assertFailsWith<IllegalArgumentException> { twice.toInstant(newYork, TransitionHandler.REQUIRE_RESOLVED) }
    }

    @Test
    fun meetingStart() {
        val meeting = Meeting("별밤 책 모임", LocalDateTime(2026, 12, 24, 20, 0), "Asia/Seoul")
        assertEquals("2026-12-24T11:00:00Z", startOf(meeting, TimeZoneContext.Bundled).toString())
    }

    @Test
    fun formats() {
        // region format
        val evening = LocalDateTime(2026, 12, 24, 20, 0)

        assertEquals("12월 24일(목) 오후 8:00", evening.format(invitationFormat))
        assertEquals("20261224", evening.date.format(LocalDate.Formats.ISO_BASIC))
        // endregion
        assertEquals("12월 25일(금) 오전 12:05", LocalDateTime(2026, 12, 25, 0, 5).format(invitationFormat))
    }

    @Test
    fun parsing() {
        // region parse
        assertEquals(LocalDate(2026, 12, 24), LocalDate.parse("2026-12-24"))
        assertNull(LocalDate.parseOrNull("2026-2-3"))
        assertNull(LocalDate.parseOrNull("2027-02-29"))
        assertFailsWith<IllegalArgumentException> { LocalDate.parse("내일") }
        // endregion
    }

    @Test
    fun serialized() {
        // region serialized
        val invitation = Invitation("별밤 책 모임", LocalDate(2026, 12, 24), Instant.parse("2026-12-20T09:00:00Z"))

        assertEquals(
            """{"title":"별밤 책 모임","day":"2026-12-24","sentAt":"2026-12-20T09:00:00Z"}""",
            Json.encodeToString(invitation),
        )
        // endregion
    }

    @Test
    fun unknownZone() {
        assertNull(TimeZoneContext.Bundled.getOrNull("Asia/Busan"))
        assertEquals("UTC", TimeZone.UTC.id)
    }
}
