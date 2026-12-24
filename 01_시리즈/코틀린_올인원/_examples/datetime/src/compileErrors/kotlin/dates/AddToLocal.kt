// 노트: 37-02_kotlinx-datetime_기초 — 시간대를 모르는 값에는 시간을 더할 수 없다
package dates.errors

import kotlin.time.Duration.Companion.hours
import kotlinx.datetime.LocalDateTime

// region add
fun ending(start: LocalDateTime): LocalDateTime = start + 2.hours // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
// endregion
