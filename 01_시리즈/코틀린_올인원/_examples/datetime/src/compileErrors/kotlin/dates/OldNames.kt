// 노트: 37-03_Instant·Clock_이전에_따른_변경 — 이름이 바뀐 프로퍼티
package dates.errors

import kotlinx.datetime.LocalDate

// region names
fun monthOf(day: LocalDate): Int = day.monthNumber // ❌ 컴파일 오류(DEPRECATION_ERROR)
fun dayOf(day: LocalDate): Int = day.dayOfMonth // ❌ 컴파일 오류(DEPRECATION_ERROR)
// endregion
