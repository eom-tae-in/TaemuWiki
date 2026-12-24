package dates

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

// 노트: 37-04_시간_의존_코드_테스트

// region hidden
class HiddenStamp {
    private var lastDay: LocalDate? = null

    fun press(): Boolean {
        val today = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())
        if (today == lastDay) return false
        lastDay = today
        return true
    }
}
// endregion

// region injected
class DailyStamp(private val clock: Clock, private val zone: TimeZone) {
    private var lastDay: LocalDate? = null
    var streak: Int = 0
        private set

    fun press(): Boolean {
        val today = clock.todayIn(zone)
        val last = lastDay
        if (today == last) return false
        streak = if (last?.plus(1, DateTimeUnit.DAY) == today) streak + 1 else 1
        lastDay = today
        return true
    }
}
// endregion

// region remind
suspend fun remindAt(moment: Instant, clock: Clock, ring: () -> Unit) {
    delay(moment - clock.now())
    ring()
}
// endregion

// region pure
fun renewalDay(joined: LocalDate, today: LocalDate): LocalDate {
    val thisYear = joined.plus(today.year - joined.year, DateTimeUnit.YEAR)
    return if (thisYear >= today) thisYear else joined.plus(today.year - joined.year + 1, DateTimeUnit.YEAR)
}
// endregion
