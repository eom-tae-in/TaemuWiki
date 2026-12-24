package dates

import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.zoneinfo.Bundled

// 노트: 37-01_시각·날짜·시간대_개념

// region zones
val seoul: TimeZone = TimeZoneContext.Bundled.get("Asia/Seoul")
val newYork: TimeZone = TimeZoneContext.Bundled.get("America/New_York")
// endregion

// region new-year
fun newYearIn(zone: TimeZone, year: Int): Instant = LocalDate(year, 1, 1).atStartOfDayIn(zone)
// endregion

// region kinds
data class Message(val text: String, val sentAt: Instant)
data class Friend(val name: String, val birthday: LocalDate)
data class Alarm(val label: String, val ringsAt: LocalTime)
data class Meeting(val title: String, val startsAt: LocalDateTime, val zoneId: String)
// endregion
