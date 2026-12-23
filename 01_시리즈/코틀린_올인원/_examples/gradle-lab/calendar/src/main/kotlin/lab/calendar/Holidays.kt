package lab.calendar

import kotlinx.datetime.LocalDate
import org.slf4j.LoggerFactory

// region holidays
private val log = LoggerFactory.getLogger("calendar")

internal val holidays: List<LocalDate> = listOf(LocalDate(2027, 1, 1), LocalDate(2027, 3, 1))

public fun nextHoliday(from: LocalDate): LocalDate {
    log.debug("{} 다음 쉬는 날을 찾아요", from)
    return holidays.first { it > from }
}
// endregion
