// 노트: 37-03_Instant·Clock_이전에_따른_변경 — 아직 컴파일되지만 옮기라고 알려 준다
package dates.errors

import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

// region zones
val seoul: TimeZone = TimeZone.of("Asia/Seoul") // ⚠️ 컴파일 경고(DEPRECATION)
fun startOf(at: LocalDateTime): Instant = at.toInstant(seoul) // ⚠️ 컴파일 경고(DEPRECATION)
// endregion
