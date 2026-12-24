package dates

import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.YearMonth
import kotlinx.datetime.daysUntil
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.serialization.Serializable

// 노트: 37-02_kotlinx-datetime_기초

// region d-day
fun dDay(today: LocalDate, event: LocalDate): String {
    val days = today.daysUntil(event)
    return when {
        days > 0 -> "D-$days"
        days == 0 -> "D-DAY"
        else -> "D+${-days}"
    }
}
// endregion

// region payments
fun paymentDays(first: LocalDate, count: Int): List<LocalDate> =
    List(count) { months -> first.plus(months, DateTimeUnit.MONTH) }
// endregion

// region thursdays
fun meetingDays(month: YearMonth): List<LocalDate> =
    month.days.filter { it.dayOfWeek == DayOfWeek.THURSDAY }
// endregion

// region start
fun startOf(meeting: Meeting, zones: TimeZoneContext): Instant =
    meeting.startsAt.toInstant(zones.get(meeting.zoneId), TransitionHandler.USE_OFFSET_BEFORE)
// endregion

// region format
private val koreanDays = DayOfWeekNames("월", "화", "수", "목", "금", "토", "일")

val invitationFormat = LocalDateTime.Format {
    monthNumber(Padding.NONE)
    chars("월 ")
    day(Padding.NONE)
    chars("일(")
    dayOfWeek(koreanDays)
    chars(") ")
    amPmMarker("오전", "오후")
    char(' ')
    amPmHour(Padding.NONE)
    char(':')
    minute()
}
// endregion

// region serializable
@Serializable
data class Invitation(val title: String, val day: LocalDate, val sentAt: Instant)
// endregion
