// 노트: 37-03_Instant·Clock_이전에_따른_변경 — 별표 두 개가 같은 이름을 데려온다
package dates.errors

// region stars
import kotlin.time.*
import kotlinx.datetime.*

fun midnight(day: LocalDate, zone: TimeZone): Instant = day.atStartOfDayIn(zone) // ❌ 컴파일 오류(OVERLOAD_RESOLUTION_AMBIGUITY)
// endregion
