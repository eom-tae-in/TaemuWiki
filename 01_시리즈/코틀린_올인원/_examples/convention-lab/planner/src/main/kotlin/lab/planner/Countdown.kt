package lab.planner

import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import lab.calendar.nextHoliday

// region countdown
public fun countdown(today: String): String {
    val start = LocalDate.parse(today)
    val days = start.daysUntil(nextHoliday(start))
    return "쉬는 날까지 ${days}일"
}
// endregion
